package hook.feature;

import hook.event.EventListener;
import hook.event.events.PacketReceiveEvent;
import hook.event.events.Render2DEvent;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ButtonSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.RgbSetting;
import hook.module.setting.SettingVisibility;
import hook.utils.EncryptedString;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_310;
import net.minecraft.class_638;
import net.minecraft.class_746;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_3417;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1308;
import net.minecraft.class_1657;
import net.minecraft.class_1792;
import net.minecraft.class_1802;
import net.minecraft.class_2586;
import net.minecraft.class_2636;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_2902;
import net.minecraft.class_243;

/** Everything of the Base Finder tab, and Storage ESP. All of them share one scan (BaseFinder) and one listener (BaseSense). */
public final class FinderModules {
    private FinderModules() {
    }

    static NumberSetting num(String name, double min, double max, double value, double step, String text) {
        NumberSetting n = new NumberSetting(hook.utils.EncryptedString.of(name), min, max, value, step);
        n.setDescription(hook.utils.EncryptedString.of(text));
        return n;
    }

    static BooleanSetting flag(String name, boolean on, String text) { return new BooleanSetting(hook.utils.EncryptedString.of(name), on).setDescription(hook.utils.EncryptedString.of(text)); }

    static String xyz(class_2338 p) { return p.method_10263() + " " + p.method_10264() + " " + p.method_10260(); }

    /** One find on the screen. */
    /** The picture for a piece of gear. */
    static UiGlyph gear(String id) {
        UiGlyph g = UiGlyph.about(id.replace("pickaxe", "mining").replace("leggings", "armor").replace("boots", "armor").replace('_', ' '));
        return g == null ? UiGlyph.of("armor") : g;
    }

    record Mark(double px, double py, double pz, String title, String note, int argb, UiGlyph tile) {
    }

    // ------------------------------------------------------------------ shared by all
    abstract static class Find extends Module {
        final NumberSetting reach = num("Range", 32, 512, 256, 16, "Only shows finds within this many blocks");
        final BooleanSetting tags = flag("Name Tags", true, "A tag over every find with what it is and how far away");
        final BooleanSetting beams = flag("Beams", true, "A beam of light you see from far away");
        final BooleanSetting lines = flag("Tracers", false, "Lines from your crosshair");
        final BooleanSetting tell = flag("Chat Alerts", true, "Writes new finds with coordinates in the chat");
        final BooleanSetting sound = flag("Alert Sound", false, "Plays a sound for every new find");
        List<Mark> marks = List.of();
        private final Set<Long> told = new HashSet<>();
        private static final List<float[]> TAKEN = new ArrayList<>();
        private static Object frame;
        private final float[] scr = new float[2];
        private int refreshAt;
        /** Milliseconds per tick, on average. */
        double spent;
        class_746 me;
        class_638 world;

        Find(String name, String text) { this(name, text, Category.DONUT); }

        Find(String name, String text, Category tab) { super(EncryptedString.of(name), EncryptedString.of(text), -1, tab); }

        boolean caves() { return false; }

        boolean scans() { return true; }

        boolean lights() { return false; }

        int every() { return 10; }

        abstract void look(List<Mark> out);

        void shapes(BaseFinder.Draw d) {
        }

        @EventListener
        public void onPacket(PacketReceiveEvent event) { BaseSense.packet(event.packet); }

        @EventListener
        public void onTick(TickEvent event) {
            this.me = this.mc.field_1724;
            this.world = this.mc.field_1687;
            if (this.me == null || this.world == null) { this.marks = List.of(); return; }
            if (this.lights()) BaseFinder.wantLit = true;
            if (this.scans()) {
                BaseFinder.tick(this.caves());
                BaseSense.tick();
            }
            int t = this.me.field_6012;
            if (t < this.refreshAt && this.refreshAt - t <= this.every()) return;
            this.refreshAt = t + this.every();
            List<Mark> out = new ArrayList<>();
            long began = System.nanoTime();
            this.look(out);
            this.spent = this.spent * 0.8 + (System.nanoTime() - began) / 1.0e6 / this.every() * 0.2;
            this.marks = out;
        }

        @Override
        public void onEnable() {
            this.told.clear();
            this.refreshAt = 0;
            super.onEnable();
        }

        @Override
        public void onDisable() {
            this.marks = List.of();
            super.onDisable();
        }

        double away(double x, double z) { return Math.hypot(x - this.me.method_23317(), z - this.me.method_23321()); }

        boolean near(class_2338 p) { return this.away(p.method_10263(), p.method_10260()) <= this.reach.getValue(); }

        /** Says it once. */
        void news(long key, String text) {
            if (!this.told.add(key)) return;
            if (this.tell.getValue()) BaseFinder.chat(String.valueOf(this.getName()), text);
            if (this.sound.getValue()) this.me.method_5783(class_3417.field_14627, 0.8f, 0.7f);
        }

        void beam(BaseFinder.Draw d, double x, double y, double z, int argb) {
            if (this.beams.getValue()) d.box(x - 0.2, y, z - 0.2, x + 0.2, 320, z + 0.2, BaseFinder.col(argb, 200), 60);
            if (this.lines.getValue()) d.tracer(new class_243(x, y, z), BaseFinder.col(argb, 230));
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            if (this.me == null || this.mc.field_1687 == null) return;
            BaseFinder.Draw d = new BaseFinder.Draw();
            this.shapes(d);
            d.render(event, true);
        }

        @EventListener
        public void onRender2D(Render2DEvent event) {
            if (!this.tags.getValue() || this.marks.isEmpty() || this.mc.field_1724 == null || this.mc.field_1690.field_1842) return;
            if (frame != event) { frame = event; TAKEN.clear(); }
            net.minecraft.class_1041 w = this.mc.method_22683();
            int ww = w.method_4489(), wh = w.method_4506();
            float gui = Math.max(1.0f, (float) w.method_4495()), u = Math.max(0.75f, wh / 1080.0f);
            event.context.method_51448().pushMatrix();
            event.context.method_51448().scale(1.0f / gui, 1.0f / gui);
            try {
                MinecraftUiRenderer ui = new MinecraftUiRenderer(event.context, gui);
                int drawn = 0;
                for (Mark m : this.marks) {
                    if (drawn >= 50) break;
                    if (!hook.utils.RenderVisibility.project(m.px, m.py, m.pz, ww, wh, this.scr)) continue;
                    float x = this.scr[0], y = this.scr[1];
                    if (x < 0 || y < 0 || x > ww || y > wh) continue;
                    drawn++;
                    String note = (m.note.isEmpty() ? "" : m.note + "  ") + (int) hook.utils.RenderVisibility.cameraDistance(m.px, m.py, m.pz) + "m";
                    float left = m.tile == null ? 11 * u : 40 * u, tw = left + Math.max(ui.textWidth(m.title, 13.5f * u, 1), ui.textWidth(note, 11 * u, 0)) + 13 * u, th = 38 * u;
                    // tags of all finders share the screen: a covered one moves up
                    for (int tries = 0; tries < 12; tries++) {
                        float[] hit = null;
                        for (float[] o : TAKEN) if (Math.abs(o[0] - x) * 2 < o[2] + tw && Math.abs(o[1] - y) * 2 < o[3] + th) { hit = o; break; }
                        if (hit == null) break;
                        y = hit[1] - (hit[3] + th) / 2 - 3 * u;
                    }
                    TAKEN.add(new float[]{x, y, tw, th});
                    ui.round(x - tw / 2, y - th / 2, tw, th, 11 * u, 0xC40C0D11);
                    ui.outline(x - tw / 2, y - th / 2, tw, th, 11 * u, Math.max(1.0f, u), m.argb & 0xFFFFFF | 0x70000000);
                    if (m.tile != null) ui.glyph(m.tile, x - tw / 2 + 11 * u, y - 10 * u, 20 * u, 0xFF000000 | m.argb, 0x4D000000 | m.argb & 0xFFFFFF);
                    ui.text(m.title, x - tw / 2 + left, y - th / 2 + 5 * u, 13.5f * u, 1, m.argb | 0xFF000000);
                    ui.text(note, x - tw / 2 + left, y - th / 2 + 21 * u, 11 * u, 0, 0xC0FFFFFF);
                }
            } finally {
                event.context.method_51448().popMatrix();
            }
        }
    }

    // ------------------------------------------------------------------ all clues of a chunk together

    record Clue(int points, String why) {
    }

    private static final Map<Long, List<Clue>> CLUES = new HashMap<>();
    private static final Map<Long, Integer> SUM = new HashMap<>();
    /** Chunks with nothing but sounds. */
    private static final Set<Long> ONLY = new HashSet<>();
    private static int cluesAt = Integer.MIN_VALUE;
    private static class_638 cluesOf;

    /** Counts per chunk: things entities tell and what is hidden, live signals. */
    private static void rateAll() {
        class_310 mc = class_310.method_1551();
        int t = mc.field_1724.field_6012;
        if (cluesOf == mc.field_1687 && t >= cluesAt && t - cluesAt < 20) return;
        cluesAt = t;
        cluesOf = mc.field_1687;
        CLUES.clear();
        SUM.clear();
        ONLY.clear();
        Map<Long, int[]> extra = new HashMap<>(); // frames, stands, pets, hidden strong, hidden common, live, machines, carts, monsters
        for (class_1297 e : mc.field_1687.method_18112()) {
            int k = entityClue(e);
            if (k < 0) k = e instanceof net.minecraft.class_1688 ? 7 : e instanceof net.minecraft.class_1569 ? 8 : -1;
            if (k >= 0) extra.computeIfAbsent(at(e.method_23317(), e.method_23321()), x -> new int[9])[k]++;
        }
        for (BaseSense.Hidden h : BaseSense.hidden()) extra.computeIfAbsent(at(h.place().method_10263(), h.place().method_10260()), x -> new int[9])[h.natural() ? 4 : 3]++;
        for (BaseSense.Ping p : BaseSense.pings()) if (p.who() == null && p.sort() != BaseSense.Sort.Far) extra.computeIfAbsent(at(p.place().field_1352, p.place().field_1350), x -> new int[9])[p.sort() == BaseSense.Sort.Machine ? 6 : 5]++;
        for (BaseFinder.ChunkData cd : BaseFinder.all()) {
            if (!BaseFinder.settled(cd)) continue;
            List<Clue> c = new ArrayList<>();
            boolean wild = !BaseFinder.natural(cd);
            int[] x = extra.getOrDefault(BaseFinder.key(cd.cx, cd.cz), new int[9]);
            int blocks = BaseFinder.baseScore(cd);
            if (blocks > 3) c.add(new Clue(Math.min(45, blocks * 3 / 2), cd.distinct + " kinds of player blocks"));
            int boxes = BaseFinder.finds(cd, BaseFinder.STORAGE, BaseFinder.STORAGE_W).size();
            if (boxes > 0) c.add(new Clue(Math.min(30, boxes * 4), boxes + (boxes == 1 ? " container" : " containers")));
            int hid = x[3] + (wild ? x[4] : 0);
            if (hid > 0) c.add(new Clue(Math.min(60, 10 + x[3] * 14 + (wild ? x[4] * 7 : 0)), hid + " hidden behind stone"));
            if (BaseFinder.litByPlayer(cd, 6, 8)) c.add(new Clue(20, "light from nowhere"));
            int lamps = 0;
            for (class_2338 p : BaseFinder.finds(cd, BaseFinder.LIGHT, BaseFinder.LIGHT_W)) if (BaseFinder.skyLight(p) == 0) lamps++;
            if (lamps > 0) c.add(new Clue(Math.min(18, 4 + lamps * 3), lamps + " lights underground"));
            int dug = cd.count(BaseFinder.TUNNEL);
            if (dug >= 4 && wild) c.add(new Clue(Math.min(15, 4 + dug / 2), "dug tunnel"));
            if (cd.count(BaseFinder.PORTAL) > 0) c.add(new Clue(12, "lit portal"));
            if (!framesOf(cd).isEmpty()) c.add(new Clue(10, "portal frame"));
            if (wild && x[7] >= 3) c.add(new Clue(Math.min(24, 6 + x[7] * 2), x[7] + " minecarts"));
            if (wild && x[8] >= 20) c.add(new Clue(14, x[8] + " monsters in one place"));
            int turned = cd.count(BaseFinder.TURNED);
            if (turned > 0) c.add(new Clue(Math.min(35, 6 + turned * 5), turned + " placed deepslate"));
            int time = grown(cd);
            if (time > 0) c.add(new Clue(time, "plants grew here for long"));
            int stuff = x[0] * 4 + x[1] * 5 + x[2] * 6;
            if (stuff > 0 && (wild || x[2] > 0)) c.add(new Clue(Math.min(28, stuff), "frames, stands or pets"));
            if (x[5] > 0) c.add(new Clue(Math.min(35, 14 + x[5] * 5), "somebody is there now"));
            if (x[6] > 0) c.add(new Clue(Math.min(20, 8 + x[6] * 4), "machine running"));
            if (c.isEmpty()) continue;
            // sounds alone can be somebody passing by
            boolean only = c.stream().allMatch(q -> q.why.startsWith("somebody") || q.why.startsWith("machine"));
            c.sort((a, b) -> b.points - a.points);
            int sum = 0;
            for (Clue q : c) sum += q.points;
            // one kind of clue alone can be chance, several together hardly
            if (only) sum = Math.min(24, sum);
            sum = Math.round(sum * (0.7f + 0.15f * Math.min(4, c.size())));
            long k = BaseFinder.key(cd.cx, cd.cz);
            CLUES.put(k, c);
            if (only) ONLY.add(k);
            SUM.put(k, sum);
        }
    }

    private static long at(double x, double z) { return BaseFinder.key((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4); }

    /** 0 = frame or painting, 1 = armor stand, 2 = pet, named or leashed, -1 = nothing. */
    private static int entityClue(class_1297 e) {
        String id = BaseFinder.entityId(e);
        if (id.equals("item_frame") || id.equals("glow_item_frame") || id.equals("painting")) return BaseFinder.naturalAt(e.method_23317(), e.method_23321()) ? -1 : 0;
        if (id.equals("armor_stand") || id.equals("end_crystal") && !BaseFinder.dimension().equals("the_end") || id.equals("hopper_minecart") || id.equals("copper_golem") || id.equals("happy_ghast")) return 1;
        if (!(e instanceof class_1309) || e instanceof class_1657) return -1;
        if (e.method_16914()) return 2;
        if (e instanceof net.minecraft.class_6025 o && o.method_66287() != null) return 2;
        if (id.equals("villager") && BaseFinder.enclosed(e) && !BaseFinder.naturalAt(e.method_23317(), e.method_23321())) return 2;
        return -1;
    }

    /** Points for plants that only get like this with a player around for hours. */
    static int grown(BaseFinder.ChunkData cd) {
        int s = 0;
        int kelp = cd.count(BaseFinder.KELP), old = cd.count(BaseFinder.KELP_GROWN);
        if (kelp >= 6 && old * 5 > kelp * 2) s += 14;
        int full = cd.count(BaseFinder.AMETHYST_FULL), bud = cd.count(BaseFinder.AMETHYST_BUD);
        if (full + bud >= 12 && full * 2 > full + bud) s += 14;
        if (cd.count(BaseFinder.BERRY_PICKED) >= 3) s += 6;
        if (cd.count(BaseFinder.VINE) >= 3) s += 12;
        return s;
    }

    private static final Map<Long, Object[]> FRAMES = new HashMap<>();
    private static class_638 framesIn;

    /** Obsidian frames without a portal in them: x, y, z of the lower corner inside, width, height, 1 = along x. */
    static List<int[]> framesOf(BaseFinder.ChunkData cd) {
        class_638 w = class_310.method_1551().field_1687;
        if (framesIn != w) { framesIn = w; FRAMES.clear(); }
        if (cd.hits[BaseFinder.OBSIDIAN].isEmpty()) return List.of();
        Object[] was = FRAMES.get(BaseFinder.key(cd.cx, cd.cz));
        if (was != null && (Long) was[0] == cd.scannedAt) return (List<int[]>) was[1];
        List<int[]> out = new ArrayList<>();
        for (class_2338 p : cd.hits[BaseFinder.OBSIDIAN]) for (int a = 0; a < 2; a++) {
            int ax = a == 0 ? 1 : 0, az = 1 - ax, x = p.method_10263(), y = p.method_10264(), z = p.method_10260();
            if (!obsidian(w, x, y + 2, z) || !free(w, x + ax, y, z + az)) continue;
            int wide = 1;
            while (wide <= 21 && free(w, x + ax * (wide + 1), y, z + az * (wide + 1))) wide++;
            int rx = x + ax * (wide + 1), rz = z + az * (wide + 1);
            if (wide < 2 || wide > 21 || !obsidian(w, rx, y, rz)) continue;
            // the lowest row only
            boolean lower = obsidian(w, x, y - 1, z) && obsidian(w, rx, y - 1, rz);
            for (int i = 1; i <= wide && lower; i++) if (!free(w, x + ax * i, y - 1, z + az * i)) lower = false;
            if (lower) continue;
            int high = 0;
            for (boolean ok = true; ok && high <= 21; ) {
                if (!obsidian(w, x, y + high, z) || !obsidian(w, rx, y + high, rz)) break;
                for (int i = 1; i <= wide && ok; i++) ok = free(w, x + ax * i, y + high, z + az * i);
                if (ok) high++;
            }
            if (high < 3) continue;
            int rows = 0;
            for (int i = 1; i <= wide; i++) { if (obsidian(w, x + ax * i, y - 1, z + az * i)) rows++; if (obsidian(w, x + ax * i, y + high, z + az * i)) rows++; }
            if (rows < wide) continue;
            // ruined portals always come with weeping blocks
            boolean ruin = false;
            for (int i = -3; i <= wide + 4 && !ruin; i++) for (int s = -3; s <= 3 && !ruin; s++) for (int h = -3; h <= high + 2; h++) if (BaseFinder.id(w.method_8320(new class_2338(x + ax * i + az * s, y + h, z + az * i + ax * s)).method_26204()).equals("crying_obsidian")) { ruin = true; break; }
            if (!ruin) out.add(new int[]{x + ax, y, z + az, wide, high, ax});
        }
        FRAMES.put(BaseFinder.key(cd.cx, cd.cz), new Object[]{cd.scannedAt, out});
        return out;
    }

    private static boolean obsidian(class_638 w, int x, int y, int z) { return BaseFinder.id(w.method_8320(new class_2338(x, y, z)).method_26204()).equals("obsidian"); }

    private static boolean free(class_638 w, int x, int y, int z) {
        class_2680 s = w.method_8320(new class_2338(x, y, z));
        return s.method_26215() || BaseFinder.id(s.method_26204()).equals("fire");
    }

    static int sumOf(int cx, int cz) { return SUM.getOrDefault(BaseFinder.key(cx, cz), 0); }

    /** A place where clues of neighbouring chunks come together. */
    record Base(int cx, int cz, int sure, double px, double py, double pz, List<Clue> clues) {
    }

    private static List<Base> BASES = List.of();
    private static int basesAt = Integer.MIN_VALUE;

    static List<Base> bases() {
        rateAll();
        if (basesAt == cluesAt) return BASES;
        basesAt = cluesAt;
        Map<Long, Double> area = new HashMap<>();
        for (BaseFinder.ChunkData cd : BaseFinder.all()) {
            int own = sumOf(cd.cx, cd.cz);
            if (own == 0) continue;
            double a = own;
            if (!ONLY.contains(BaseFinder.key(cd.cx, cd.cz))) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) a += sumOf(cd.cx + x, cd.cz + z) * 0.4;
            area.put(BaseFinder.key(cd.cx, cd.cz), a);
        }
        List<Base> out = new ArrayList<>();
        for (BaseFinder.ChunkData cd : BaseFinder.all()) {
            long k = BaseFinder.key(cd.cx, cd.cz);
            Double a = area.get(k);
            if (a == null) continue;
            boolean top = true;
            for (int x = -2; x <= 2 && top; x++) for (int z = -2; z <= 2; z++) {
                Double o = area.get(BaseFinder.key(cd.cx + x, cd.cz + z));
                if (o != null && (o > a || o.equals(a) && (x < 0 || x == 0 && z < 0))) { top = false; break; }
            }
            if (!top) continue;
            double sx = 0, sy = 0, sz = 0, n = 0;
            for (int kind : new int[]{BaseFinder.STORAGE, BaseFinder.BASE, BaseFinder.LIGHT, BaseFinder.STORAGE_W, BaseFinder.BASE_W, BaseFinder.TURNED, BaseFinder.PORTAL}) for (class_2338 p : cd.hits[kind]) {
                double w = kind == BaseFinder.STORAGE || kind == BaseFinder.BASE ? 3 : 1;
                sx += p.method_10263() * w; sy += p.method_10264() * w; sz += p.method_10260() * w; n += w;
            }
            for (BaseSense.Hidden h : BaseSense.hidden()) if (at(h.place().method_10263(), h.place().method_10260()) == k) { sx += h.place().method_10263() * 3; sy += h.place().method_10264() * 3; sz += h.place().method_10260() * 3; n += 3; }
            boolean some = n > 0;
            out.add(new Base(cd.cx, cd.cz, (int) Math.round(100 * (1 - Math.exp(-a / 42.0))), some ? sx / n + 0.5 : cd.centerX(), some ? sy / n + 0.5 : BaseFinder.feetY(), some ? sz / n + 0.5 : cd.centerZ(), CLUES.getOrDefault(k, List.of())));
        }
        out.sort((p, q) -> q.sure - p.sure);
        BASES = out;
        return out;
    }

    static int heat(int sure) {
        float f = Math.max(0, Math.min(1, (sure - 30) / 65.0f));
        return 0xFF000000 | Color.HSBtoRGB((1 - f) * 0.16f, 0.75f, 1.0f) & 0xFFFFFF;
    }

    // =================================================================== Base Finder
    public static final class Bases extends Find {
        public enum Level { Sure, Likely, Everything }

        private final ModeSetting<Level> level = new ModeSetting<>(EncryptedString.of("Show"), Level.Likely, Level.class).setDescription(EncryptedString.of("Sure: only bases with several clear clues. Likely: the good middle. Everything: also weak hints"));
        private final BooleanSetting reasons = flag("Show Reasons", true, "Writes on the tag what gave the base away");
        private final BooleanSetting frame = flag("Mark Chunk", true, "Draws a frame around the chunk");

        public Bases() {
            super("Base Finder", "Puts all clues together and shows where a base is, how sure that is and why");
            ButtonSetting copy = new ButtonSetting(EncryptedString.of("Copy All Bases"), () -> {
                StringBuilder b = new StringBuilder();
                for (Base x : this.list()) b.append((int) x.px).append(' ').append((int) x.py).append(' ').append((int) x.pz).append("  ").append(x.sure).append("%\n");
                this.mc.field_1774.method_1455(b.toString());
                BaseFinder.chat("Base Finder", this.list().size() + " bases copied");
            });
            copy.setDescription(EncryptedString.of("Copies the coordinates of everything it shows right now"));
            this.addSettings(this.level, this.reasons, this.reach, this.beams, this.frame, this.tags, this.lines, this.tell, this.sound, copy);
            this.moreSettings(this.lines, this.tags);
        }

        @Override
        boolean caves() { return true; }

        private List<Base> list() {
            int min = this.level.isMode(Level.Sure) ? 80 : this.level.isMode(Level.Likely) ? 55 : 25;
            List<Base> out = new ArrayList<>();
            if (this.me != null) for (Base b : bases()) if (b.sure >= min && this.away(b.px, b.pz) <= this.reach.getValue()) out.add(b);
            return out;
        }

        List<Base> testList() { return this.list(); }

        @Override
        void look(List<Mark> out) {
            for (Base b : this.list()) {
                StringBuilder why = new StringBuilder();
                for (int i = 0; i < Math.min(2, b.clues.size()); i++) why.append(i > 0 ? ", " : "").append(b.clues.get(i).why);
                this.news(BaseFinder.key(b.cx >> 1, b.cz >> 1), b.sure + "% at " + (int) b.px + " " + (int) b.py + " " + (int) b.pz + ": " + why);
                out.add(new Mark(b.px, b.py + 2, b.pz, "Base " + b.sure + "%", this.reasons.getValue() ? why.toString() : "", heat(b.sure), UiGlyph.of("home")));
            }
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (Base b : this.list()) {
                this.beam(d, b.px, b.py, b.pz, heat(b.sure));
                if (this.frame.getValue()) d.chunk(b.cx, b.cz, b.py, BaseFinder.col(heat(b.sure), 200), 20);
            }
        }
    }

    // =================================================================== Stash Finder
    public static final class Stashes extends Find {
        private final NumberSetting least = num("Smallest Stash", 2, 40, 4, 1, "Containers that must stand together");
        private final NumberSetting gap = num("Distance Between", 2, 16, 6, 1, "Blocks between two containers of the same stash");
        private final BooleanSetting hidden = flag("Count Hidden Ones", true, "Also containers the server hides behind stone");
        private final BooleanSetting natural = flag("Skip Villages", true, "Leaves out chests in villages, mineshafts and other structures");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFFFFB84D);
        private List<List<class_2338>> groups = List.of();

        public Stashes() {
            super("Stash Finder", "Finds many containers in one place: stashes, storage rooms and shops");
            this.addSettings(this.least, this.gap, this.hidden, this.natural, this.color, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.gap, this.lines, this.tags);
        }

        int testGroups() { return this.groups.size(); }

        @Override
        void look(List<Mark> out) {
            Map<class_2338, String> all = new LinkedHashMap<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                if (this.away(cd.centerX(), cd.centerZ()) > this.reach.getValue()) continue;
                List<class_2338> l = new ArrayList<>(this.natural.getValue() ? BaseFinder.finds(cd, BaseFinder.STORAGE, BaseFinder.STORAGE_W) : cd.hits[BaseFinder.STORAGE]);
                if (!this.natural.getValue()) l.addAll(cd.hits[BaseFinder.STORAGE_W]);
                for (class_2338 p : l) all.put(p, BaseFinder.id(this.world.method_8320(p).method_26204()));
            }
            if (this.hidden.getValue()) for (BaseSense.Hidden h : BaseSense.hidden()) if (this.near(h.place())) all.putIfAbsent(h.place(), h.type());
            List<class_2338> open = new ArrayList<>(all.keySet());
            List<List<class_2338>> found = new ArrayList<>();
            double g = this.gap.getValue() + 1;
            while (!open.isEmpty()) {
                List<class_2338> group = new ArrayList<>();
                ArrayDeque<class_2338> todo = new ArrayDeque<>(List.of(open.remove(open.size() - 1)));
                while (!todo.isEmpty()) {
                    class_2338 p = todo.poll();
                    group.add(p);
                    for (int i = open.size() - 1; i >= 0; i--) if (open.get(i).method_10262(p) <= g * g) todo.add(open.remove(i));
                }
                if (group.size() < this.least.getIntValue()) continue;
                found.add(group);
                Map<String, Integer> kinds = new HashMap<>();
                double x = 0, y = 0, z = 0;
                for (class_2338 p : group) {
                    String id = all.get(p);
                    kinds.merge(id.endsWith("shulker_box") ? "shulkers" : id.contains("chest") ? "chests" : id.equals("barrel") ? "barrels" : "others", 1, Integer::sum);
                    x += p.method_10263(); y += p.method_10264(); z += p.method_10260();
                }
                StringBuilder b = new StringBuilder();
                kinds.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue()).limit(3).forEach(e -> b.append(b.isEmpty() ? "" : ", ").append(e.getValue()).append(' ').append(e.getKey()));
                int n = group.size();
                class_2338 mid = new class_2338((int) (x / n), (int) (y / n), (int) (z / n));
                this.news(BaseFinder.key(mid.method_10263() >> 4, mid.method_10260() >> 4), n + " containers at " + xyz(mid) + ": " + b);
                out.add(new Mark(x / n + 0.5, y / n + 2.2, z / n + 0.5, n + " containers", b.toString(), this.color.getArgb(), kinds.containsKey("shulkers") ? UiGlyph.of("shulker") : UiGlyph.of("chest")));
            }
            this.groups = found;
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            Color c = BaseFinder.col(this.color.getArgb(), 230);
            for (List<class_2338> g : this.groups) {
                double x1 = 1e9, y1 = 1e9, z1 = 1e9, x2 = -1e9, y2 = -1e9, z2 = -1e9;
                for (class_2338 p : g) {
                    d.block(p, c, 60);
                    x1 = Math.min(x1, p.method_10263()); y1 = Math.min(y1, p.method_10264()); z1 = Math.min(z1, p.method_10260());
                    x2 = Math.max(x2, p.method_10263() + 1); y2 = Math.max(y2, p.method_10264() + 1); z2 = Math.max(z2, p.method_10260() + 1);
                }
                d.box(x1 - 0.3, y1 - 0.3, z1 - 0.3, x2 + 0.3, y2 + 0.3, z2 + 0.3, c, 12);
                this.beam(d, (x1 + x2) / 2, y2, (z1 + z2) / 2, this.color.getArgb());
            }
        }
    }

    // =================================================================== Hidden Containers
    public static final class HiddenOnes extends Find {
        private final BooleanSetting common = flag("Also Common Ones", true, "Chests, furnaces and hoppers too. Off: only things players place, like shulkers and ender chests");
        private final BooleanSetting quiet = flag("Skip Structures", true, "Leaves out what stands in villages, trial chambers and mineshafts");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFFFF4D9D);
        private List<BaseSense.Hidden> show = List.of();

        public HiddenOnes() {
            super("Hidden Containers", "Shows chests, shulkers and furnaces the server announces but hides behind stone");
            this.addSettings(this.common, this.quiet, this.color, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags);
        }

        int testCount() { return this.show.size(); }

        @Override
        void look(List<Mark> out) {
            List<BaseSense.Hidden> l = new ArrayList<>();
            for (BaseSense.Hidden h : BaseSense.hidden()) {
                class_2338 p = h.place();
                if (!this.near(p) || h.natural() && (!this.common.getValue() || this.quiet.getValue() && BaseFinder.naturalAt(p.method_10263(), p.method_10260()))) continue;
                l.add(h);
                this.news(p.method_10063(), BaseSense.words(h.type()) + " hidden at " + xyz(p));
                out.add(new Mark(p.method_10263() + 0.5, p.method_10264() + 1.8, p.method_10260() + 0.5, BaseSense.words(h.type()), "hidden", this.color.getArgb(), h.type().contains("shulker") ? UiGlyph.of("shulker") : UiGlyph.of("chest")));
            }
            this.show = l;
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (BaseSense.Hidden h : this.show) {
                class_2338 p = h.place();
                d.block(p, BaseFinder.col(this.color.getArgb(), 235), 80);
                this.beam(d, p.method_10263() + 0.5, p.method_10264() + 1, p.method_10260() + 0.5, this.color.getArgb());
            }
        }
    }

    // =================================================================== Activity Finder
    public static final class Activity extends Find {
        private final BooleanSetting boxes = flag("Containers", true, "Chests, barrels and shulkers being opened"), people = flag("Players", true, "Steps, eating and other sounds of players you don't see"),
            building = flag("Building and Mining", true, "Blocks being placed, broken or mined, doors"), machines = flag("Machines", true, "Pistons, dispensers and crafters"), work = flag("Workstations", true, "Anvils, enchanting tables and the like"), world2 = flag("World Events", true, "Withers, dragons and end portals anywhere on the server, with the direction");
        private final NumberSetting stay = num("Keep For", 5, 600, 60, 5, "Seconds a signal stays on the screen");
        private final BooleanSetting seen = flag("Hide Visible Players", true, "Nothing from players you can see anyway");

        public Activity() {
            super("Activity Finder", "Shows what happens right now up to 64 blocks away, even behind walls: opened chests, mining, steps, machines");
            this.addSettings(this.boxes, this.people, this.building, this.machines, this.work, this.world2, this.stay, this.seen, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags, this.seen);
            this.beams.setValue(false);
        }

        @Override
        int every() { return 4; }

        private boolean wants(BaseSense.Ping p) {
            if (p.age() > this.stay.getValue() * 1000 || this.seen.getValue() && p.who() != null) return false;
            return (switch (p.sort()) {
                case Container -> this.boxes;
                case Somebody -> this.people;
                case Building -> this.building;
                case Machine -> this.machines;
                case Far -> this.world2;
                default -> this.work;
            }).getValue();
        }

        static int tint(BaseSense.Sort s) {
            return switch (s) {
                case Container -> 0xFFFFB84D;
                case Somebody -> 0xFFFF5C6C;
                case Building -> 0xFF5CC8FF;
                case Machine -> 0xFFB48CFF;
                case Far -> 0xFFFFE066;
                default -> 0xFF5CFFA8;
            };
        }

        static UiGlyph tile(BaseSense.Sort s) {
            return switch (s) {
                case Container -> UiGlyph.of("chest");
                case Somebody -> UiGlyph.of("person");
                case Building -> UiGlyph.of("pickaxe");
                case Machine -> UiGlyph.of("piston");
                case Far -> UiGlyph.of("spark");
                default -> UiGlyph.of("anvil");
            };
        }

        int testCount() { int n = 0; for (BaseSense.Ping p : BaseSense.pings()) if (this.wants(p)) n++; return n; }

        @Override
        void look(List<Mark> out) {
            for (BaseSense.Ping p : BaseSense.pings()) {
                if (!this.wants(p)) continue;
                class_243 v = p.place();
                // the same spot is only reported again after a quarter of an hour
                this.news(at(v.field_1352, v.field_1350) * 31 + p.sort().ordinal() + (p.since() / 900_000L) * 7919, p.what() + " at " + (int) Math.floor(v.field_1352) + " " + (int) Math.floor(v.field_1351) + " " + (int) Math.floor(v.field_1350));
                out.add(new Mark(v.field_1352, v.field_1351 + 1, v.field_1350, p.what(), (p.who() == null ? "" : p.who() + "  ") + p.age() / 1000 + "s ago", tint(p.sort()), tile(p.sort())));
            }
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (BaseSense.Ping p : BaseSense.pings()) {
                if (!this.wants(p)) continue;
                class_243 v = p.place();
                float old = Math.min(1, p.age() / (float) (this.stay.getValue() * 1000));
                // a ring that grows while the signal is fresh
                double r = 0.5 + Math.min(1.0, p.age() / 700.0) * 0.6;
                d.box(v.field_1352 - r, v.field_1351 - r, v.field_1350 - r, v.field_1352 + r, v.field_1351 + r, v.field_1350 + r, BaseFinder.col(tint(p.sort()), (int) (230 * (1 - old * 0.7f))), (int) (60 * (1 - old)));
                this.beam(d, v.field_1352, v.field_1351, v.field_1350, tint(p.sort()));
            }
        }
    }

    // =================================================================== Visited Chunks
    public static final class Visited extends Find {
        public enum View { Visited, New, Both }

        private final ModeSetting<View> view = new ModeSetting<>(EncryptedString.of("Show"), View.Visited, View.class).setDescription(EncryptedString.of("Visited: players were here before, follow the trail. New: nobody was ever here"));
        private final RgbSetting old = new RgbSetting(EncryptedString.of("Visited Color"), 0xFF3DDC84), fresh = new RgbSetting(EncryptedString.of("New Color"), 0xFFFF4D5E);
        private final NumberSetting fill = num("Fill", 0, 120, 26, 2, "How solid the chunks are drawn"), below = num("Height Below You", 0, 64, 10, 1, "How far under you the map lies");
        private boolean warned;

        public Visited() {
            super("Visited Chunks", "Shows which chunks players have been in before, so you can follow their way to a base");
            this.addSettings(this.view, this.old, this.fresh, this.fill, this.below, this.reach);
            SettingVisibility.set(this.old, () -> !this.view.isMode(View.New));
            SettingVisibility.set(this.fresh, () -> !this.view.isMode(View.Visited));
            this.tell.setValue(false);
        }

        @Override
        public void onEnable() {
            this.warned = false;
            super.onEnable();
        }

        @Override
        void look(List<Mark> out) {
            if (this.warned || !BaseSense.agesUseless()) return;
            this.warned = true;
            BaseFinder.chat("Visited Chunks", "This server packs its chunks in a way that hides their age, so nothing can be told here");
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            if (BaseSense.agesUseless()) return;
            double y = this.me.method_23318() - this.below.getValue();
            int cx = (int) Math.floor(this.me.method_23317()) >> 4, cz = (int) Math.floor(this.me.method_23321()) >> 4, r = this.reach.getIntValue() >> 4;
            for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
                int a = BaseSense.ageOf(x, z);
                if (a == 0 || a < 0 && this.view.isMode(View.New) || a > 0 && this.view.isMode(View.Visited)) continue;
                int c = (a < 0 ? this.old : this.fresh).getArgb();
                d.region(x, z, y, BaseFinder.col(c, 200), this.fill.getIntValue(), BaseSense.ageOf(x, z - 1) == a, BaseSense.ageOf(x + 1, z) == a, BaseSense.ageOf(x, z + 1) == a, BaseSense.ageOf(x - 1, z) == a);
            }
        }
    }

    // =================================================================== Light Finder
    public static final class Lights extends Find {
        private final BooleanSetting lamps = flag("Torches and Lamps", true, "Lights players placed, outside of villages and other structures");
        private final BooleanSetting under = flag("Only Underground", true, "Leaves out lights under the open sky");
        private final BooleanSetting glow = flag("Light From Nowhere", true, "Air that is lit although nothing you see there gives light: a hidden base");
        private final NumberSetting bright = num("Lowest Brightness", 6, 15, 8, 1, "How bright such air must be");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Lamp Color"), 0xFFFFE066), glowColor = new RgbSetting(EncryptedString.of("Nowhere Color"), 0xFFFF7A3D);
        private List<class_2338> show = List.of(), odd = List.of(), peaks = List.of();

        public Lights() {
            super("Light Finder", "Finds torches and lamps in caves, and light whose source the server hides from you");
            this.addSettings(this.lamps, this.under, this.glow, this.bright, this.color, this.glowColor, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags, this.bright);
            SettingVisibility.set(this.under, this.lamps::getValue);
            SettingVisibility.set(this.color, this.lamps::getValue);
            SettingVisibility.set(this.glowColor, this.glow::getValue);
        }

        int testLamps() { return this.show.size(); }

        int testOdd() { return this.peaks.size(); }

        @Override
        boolean caves() { return true; }

        @Override
        boolean lights() { return this.glow.getValue(); }

        @Override
        int every() { return 20; }

        @Override
        void look(List<Mark> out) {
            List<class_2338> a = new ArrayList<>(), b = new ArrayList<>(), c = new ArrayList<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                if (this.away(cd.centerX(), cd.centerZ()) > this.reach.getValue()) continue;
                if (this.lamps.getValue()) {
                    int n = a.size();
                    for (class_2338 p : BaseFinder.finds(cd, BaseFinder.LIGHT, BaseFinder.LIGHT_W)) if (!this.under.getValue() || BaseFinder.skyLight(p) == 0) a.add(p);
                    if (a.size() > n) {
                        class_2338 p = a.get(n);
                        this.news(p.method_10063(), (a.size() - n) + " lights at " + xyz(p));
                        out.add(new Mark(p.method_10263() + 0.5, p.method_10264() + 1.6, p.method_10260() + 0.5, a.size() - n == 1 ? BaseSense.words(BaseFinder.id(this.world.method_8320(p).method_26204())) : (a.size() - n) + " lights", "", this.color.getArgb(), UiGlyph.of("bulb")));
                    }
                }
                if (this.glow.getValue() && BaseFinder.litByPlayer(cd, 6, this.bright.getIntValue()) && cd.litPeak != null) {
                    b.addAll(cd.litSpots);
                    c.add(cd.litPeak);
                    this.news(cd.litPeak.method_10063() ^ 77, "Light from nowhere at " + xyz(cd.litPeak));
                    out.add(new Mark(cd.litPeak.method_10263() + 0.5, cd.litPeak.method_10264() + 1.2, cd.litPeak.method_10260() + 0.5, "Light from nowhere", "level " + cd.litPeakLevel, this.glowColor.getArgb(), UiGlyph.of("bulb")));
                }
            }
            this.show = a;
            this.odd = b;
            this.peaks = c;
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (class_2338 p : this.show) d.block(p, BaseFinder.col(this.color.getArgb(), 230), 70);
            int n = 0;
            for (class_2338 p : this.odd) if (n++ < 1500) d.block(p, BaseFinder.col(this.glowColor.getArgb(), 90), 26);
            for (class_2338 p : this.peaks) this.beam(d, p.method_10263() + 0.5, p.method_10264() + 0.5, p.method_10260() + 0.5, this.glowColor.getArgb());
        }
    }

    // =================================================================== Tunnel Finder
    public static final class Tunnels extends Find {
        private final BooleanSetting flat = flag("Tunnels", true, "Dead straight tunnels, caves never make those"), shafts = flag("Shafts", true, "1x1 holes straight down, often with a ladder or water. Says if somebody covered the top"), stairs = flag("Staircases", true, "Narrow stairs dug down through the stone");
        private final NumberSetting least = num("Shortest Tunnel", 6, 60, 10, 1, "Tunnel blocks that must belong together"), deep = num("Shortest Shaft", 4, 40, 8, 1, "How deep a hole must be");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Tunnel Color"), 0xFF66D9FF), shaftColor = new RgbSetting(EncryptedString.of("Shaft Color"), 0xFF7CFF9B);
        private final Map<Long, List<int[]>> holes = new HashMap<>();
        private final Map<Long, List<int[]>> ways = new HashMap<>();
        private final Map<Long, Long> read = new HashMap<>();
        private final List<BaseFinder.ChunkData> queue = new ArrayList<>();
        private List<List<class_2338>> runs = List.of();
        private class_638 of;

        public Tunnels() {
            super("Tunnel Finder", "Finds tunnels and shafts players dug and shows where they lead");
            this.addSettings(this.flat, this.least, this.shafts, this.deep, this.stairs, this.color, this.shaftColor, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags);
            SettingVisibility.set(this.least, this.flat::getValue);
            SettingVisibility.set(this.color, this.flat::getValue);
            SettingVisibility.set(this.deep, this.shafts::getValue);
            SettingVisibility.set(this.shaftColor, this.shafts::getValue);
            this.beams.setValue(false);
        }

        int testRuns() { return this.runs.size(); }

        int testShafts() { int n = 0; for (List<int[]> l : this.holes.values()) for (int[] h : l) if (h[2] - h[1] + 1 >= this.deep.getIntValue()) n++; return n; }

        @Override
        boolean caves() { return true; }

        @Override
        int every() { return 20; }

        private boolean wall(class_2338.class_2339 m, int x, int y, int z) {
            class_2680 s = this.world.method_8320(m.method_10103(x, y, z));
            return s.method_26225();
        }

        private static boolean open(class_2680 s) {
            if (s.method_26215()) return true;
            String id = BaseFinder.id(s.method_26204());
            return id.equals("ladder") || id.equals("water") || id.equals("scaffolding");
        }

        int testStairs() { int n = 0; for (List<int[]> l : this.ways.values()) n += l.size(); return n; }

        int testCovered() { int n = 0; for (List<int[]> l : this.holes.values()) for (int[] h : l) if (this.covered(h)) n++; return n; }

        /** Stone on top although the surface is right above it. */
        private boolean covered(int[] h) {
            int top = this.world.method_8624(class_2902.class_2903.field_13197, h[0], h[3]);
            return top > h[2] + 1 && top - h[2] <= 6;
        }

        private boolean step(class_2338.class_2339 m, int x, int y, int z, int sx, int sz) {
            if (!this.world.method_8320(m.method_10103(x, y, z)).method_26215() || !this.wall(m, x, y - 1, z) || !this.world.method_8320(m.method_10103(x, y + 1, z)).method_26215()) return false;
            for (int h = 0; h < 2; h++) if (!this.wall(m, x + sx, y + h, z + sz) || !this.wall(m, x - sx, y + h, z - sz)) return false;
            for (int h = 2; h <= 4; h++) if (this.wall(m, x, y + h, z)) return true;
            return false;
        }

        /** One wide, a wall on both sides, one down with every step. */
        private void stairsOf(BaseFinder.ChunkData cd) {
            List<int[]> out = new ArrayList<>();
            Object c = this.world.method_2935().method_2857(cd.cx, cd.cz, net.minecraft.class_2806.field_12803, false);
            if (!(c instanceof class_2818 chunk)) return;
            class_2338.class_2339 m = new class_2338.class_2339();
            var secs = chunk.method_12006();
            int x0 = cd.cx << 4, z0 = cd.cz << 4, low = chunk.method_31607();
            for (int i = 0; i < secs.length; i++) {
                if (secs[i].method_38292() || !secs[i].method_19523(class_2680::method_26215)) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    if (!secs[i].method_12254(x, y, z).method_26215()) continue;
                    if (y > 0 && !secs[i].method_12254(x, y - 1, z).method_26225()) continue;
                    int wx = x0 + x, wy = low + i * 16 + y, wz = z0 + z;
                    for (class_2350 d : class_2350.class_2353.field_11062) {
                        int dx = d.method_10148(), dz = d.method_10165();
                        // begins at the top
                        if (!this.step(m, wx, wy, wz, dz, dx) || this.step(m, wx - dx, wy + 1, wz - dz, dz, dx)) continue;
                        int n = 1;
                        while (n < 200 && this.step(m, wx + dx * n, wy - n, wz + dz * n, dz, dx)) n++;
                        if (n >= 7) out.add(new int[]{wx, wy, wz, dx, dz, n});
                    }
                }
            }
            this.ways.put(BaseFinder.key(cd.cx, cd.cz), out);
        }

        /** Columns of air with stone on all four sides. */
        private void shaftsOf(BaseFinder.ChunkData cd) {
            List<int[]> out = new ArrayList<>();
            Object c = this.world.method_2935().method_2857(cd.cx, cd.cz, net.minecraft.class_2806.field_12803, false);
            if (!(c instanceof class_2818 chunk)) return;
            class_2338.class_2339 m = new class_2338.class_2339();
            var secs = chunk.method_12006();
            int x0 = cd.cx << 4, z0 = cd.cz << 4, low = chunk.method_31607();
            int[] from = new int[256];
            java.util.Arrays.fill(from, Integer.MIN_VALUE);
            for (int i = 0; i <= secs.length; i++) {
                // plain air or plain stone can't hold a shaft
                boolean mixed = i < secs.length && !secs[i].method_38292() && secs[i].method_19523(Tunnels::open);
                for (int k = 0; k < 256; k++) {
                    int x = x0 + (k & 15), z = z0 + (k >> 4);
                    for (int y = low + i * 16; y < low + i * 16 + 16; y++) {
                        boolean open = mixed && open(secs[i].method_12254(x & 15, y & 15, z & 15)) && this.wall(m, x + 1, y, z) && this.wall(m, x - 1, y, z) && this.wall(m, x, y, z + 1) && this.wall(m, x, y, z - 1);
                        if (open) { if (from[k] == Integer.MIN_VALUE) from[k] = y; continue; }
                        if (from[k] != Integer.MIN_VALUE && y - from[k] >= 4) out.add(new int[]{x, from[k], y - 1, z});
                        from[k] = Integer.MIN_VALUE;
                        if (!mixed) break;
                    }
                }
            }
            // ragged rock has several next to each other, a dug one stands alone; the nether is full of small ones
            boolean nether = BaseFinder.dimension().equals("the_nether");
            List<int[]> lone = new ArrayList<>();
            for (int[] h : out) {
                boolean alone = !nether || h[2] - h[1] >= 24;
                for (int[] o : out) if (o != h && Math.abs(o[0] - h[0]) <= 3 && Math.abs(o[3] - h[3]) <= 3 && o[1] <= h[2] && o[2] >= h[1]) alone = false;
                if (alone) lone.add(h);
            }
            this.holes.put(BaseFinder.key(cd.cx, cd.cz), lone);
        }

        @Override
        public void onTick(TickEvent event) {
            super.onTick(event);
            if (this.world == null || this.me == null || !this.shafts.getValue() && !this.stairs.getValue()) return;
            if (this.of != this.world) { this.of = this.world; this.holes.clear(); this.ways.clear(); this.read.clear(); }
            // one or two chunks per tick
            long end = hook.utils.Perf.deadline(1.5);
            if (this.me.field_6012 % 20 == 0 || this.queue.isEmpty()) {
                this.queue.clear();
                for (BaseFinder.ChunkData cd : BaseFinder.all()) { Long was = this.read.get(BaseFinder.key(cd.cx, cd.cz)); if (was == null || was != cd.scannedAt) this.queue.add(cd); }
                this.queue.sort(java.util.Comparator.comparingDouble(cd -> -this.away(cd.centerX(), cd.centerZ())));
            }
            while (!this.queue.isEmpty() && System.nanoTime() < end) {
                BaseFinder.ChunkData cd = this.queue.remove(this.queue.size() - 1); // the nearest is last
                long k = BaseFinder.key(cd.cx, cd.cz);
                Long was = this.read.get(k);
                if (was != null && was == cd.scannedAt || this.away(cd.centerX(), cd.centerZ()) > this.reach.getValue()) continue;
                this.read.put(k, cd.scannedAt);
                this.shaftsOf(cd);
                this.stairsOf(cd);
            }
        }

        @Override
        void look(List<Mark> out) {
            List<List<class_2338>> found = new ArrayList<>();
            if (this.flat.getValue()) {
                Set<class_2338> open = new HashSet<>();
                for (BaseFinder.ChunkData cd : BaseFinder.all()) if (this.away(cd.centerX(), cd.centerZ()) <= this.reach.getValue() && BaseFinder.settled(cd) && !BaseFinder.natural(cd)) open.addAll(cd.hits[BaseFinder.TUNNEL]);
                while (!open.isEmpty()) {
                    class_2338 first = open.iterator().next();
                    open.remove(first);
                    List<class_2338> run = new ArrayList<>();
                    ArrayDeque<class_2338> todo = new ArrayDeque<>(List.of(first));
                    while (!todo.isEmpty()) {
                        class_2338 p = todo.poll();
                        run.add(p);
                        for (int x = -3; x <= 3; x++) for (int y = -1; y <= 1; y++) for (int z = -3; z <= 3; z++) {
                            class_2338 q = p.method_10069(x, y, z);
                            if (open.remove(q)) todo.add(q);
                        }
                    }
                    if (run.size() < this.least.getIntValue()) continue;
                    found.add(run);
                    // the end that is furthest from us is where it leads
                    class_2338 far = run.get(0);
                    for (class_2338 p : run) if (this.away(p.method_10263(), p.method_10260()) > this.away(far.method_10263(), far.method_10260())) far = p;
                    this.news(first.method_10063() >> 8, "Tunnel at " + xyz(first) + ", leads to " + xyz(far));
                    out.add(new Mark(far.method_10263() + 0.5, far.method_10264() + 1.5, far.method_10260() + 0.5, "Tunnel end", run.size() + " blocks", this.color.getArgb(), UiGlyph.of("pickaxe")));
                }
            }
            this.runs = found;
            if (this.shafts.getValue()) for (List<int[]> l : this.holes.values()) for (int[] h : l) {
                int len = h[2] - h[1] + 1;
                if (len < this.deep.getIntValue() || this.away(h[0], h[3]) > this.reach.getValue() || BaseFinder.naturalAt(h[0], h[3])) continue;
                class_2338 top = new class_2338(h[0], h[2], h[3]);
                String what = this.covered(h) ? "Covered shaft" : "Shaft";
                this.news(top.method_10063(), what + " at " + xyz(top) + ", " + len + " deep");
                out.add(new Mark(h[0] + 0.5, h[2] + 1.2, h[3] + 0.5, what, len + " deep", this.shaftColor.getArgb(), UiGlyph.of("ladder")));
            }
            if (this.stairs.getValue()) for (List<int[]> l : this.ways.values()) for (int[] w : l) {
                if (this.away(w[0], w[2]) > this.reach.getValue() || BaseFinder.naturalAt(w[0], w[2])) continue;
                class_2338 end = new class_2338(w[0] + w[3] * (w[5] - 1), w[1] - w[5] + 1, w[2] + w[4] * (w[5] - 1));
                this.news(end.method_10063(), "Stairs at " + w[0] + " " + w[1] + " " + w[2] + ", down to " + xyz(end));
                out.add(new Mark(end.method_10263() + 0.5, end.method_10264() + 1.5, end.method_10260() + 0.5, "Dug stairs", w[5] + " steps", this.shaftColor.getArgb(), UiGlyph.of("ladder")));
            }
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (List<class_2338> r : this.runs) for (class_2338 p : r) d.block(p, BaseFinder.col(this.color.getArgb(), 150), 34);
            if (this.stairs.getValue()) for (List<int[]> l : this.ways.values()) for (int[] w : l) if (this.away(w[0], w[2]) <= this.reach.getValue() && !BaseFinder.naturalAt(w[0], w[2]))
                for (int i = 0; i < w[5]; i++) d.block(new class_2338(w[0] + w[3] * i, w[1] - i, w[2] + w[4] * i), BaseFinder.col(this.shaftColor.getArgb(), 190), 34);
            if (this.shafts.getValue()) for (List<int[]> l : this.holes.values()) for (int[] h : l) {
                if (h[2] - h[1] + 1 < this.deep.getIntValue() || this.away(h[0], h[3]) > this.reach.getValue() || BaseFinder.naturalAt(h[0], h[3])) continue;
                d.box(h[0] + 0.05, h[1], h[3] + 0.05, h[0] + 0.95, h[2] + 1, h[3] + 0.95, BaseFinder.col(this.shaftColor.getArgb(), 210), 40);
                this.beam(d, h[0] + 0.5, h[2] + 1, h[3] + 0.5, this.shaftColor.getArgb());
            }
        }
    }

    // =================================================================== Growth Finder
    public static final class Growth extends Find {
        private final BooleanSetting kelp = flag("Kelp", true, "Fresh kelp never gets older than 23, older kelp grew while a player was near"), stone = flag("Amethyst", true, "Geodes with mostly full crystals"), berry = flag("Berry Bushes", true, "Bushes somebody picked or planted"), vines = flag("Vines", true, "Vines that hang much longer than trees come with");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFFC77DFF);
        private List<BaseFinder.ChunkData> show = List.of();

        public Growth() {
            super("Growth Finder", "Shows chunks where plants and crystals had hours to grow, so a player lives or waits there");
            this.addSettings(this.kelp, this.stone, this.vines, this.berry, this.color, this.reach, this.beams, this.tags, this.tell, this.sound);
            this.moreSettings(this.tags);
        }

        int testCount() { return this.show.size(); }

        @Override
        int every() { return 20; }

        @Override
        void look(List<Mark> out) {
            List<BaseFinder.ChunkData> l = new ArrayList<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                if (this.away(cd.centerX(), cd.centerZ()) > this.reach.getValue()) continue;
                int all = cd.count(BaseFinder.KELP), old = cd.count(BaseFinder.KELP_GROWN), full = cd.count(BaseFinder.AMETHYST_FULL), bud = cd.count(BaseFinder.AMETHYST_BUD), picked = cd.count(BaseFinder.BERRY_PICKED);
                String why = null;
                class_2338 p = null;
                if (this.kelp.getValue() && all >= 6 && old * 5 > all * 2) { why = old * 100 / all + "% old kelp"; p = cd.hits[BaseFinder.KELP_GROWN].get(0); }
                else if (this.stone.getValue() && full + bud >= 12 && full * 2 > full + bud) { why = full * 100 / (full + bud) + "% full crystals"; p = cd.hits[BaseFinder.AMETHYST_FULL].get(0); }
                else if (this.berry.getValue() && picked >= 3) { why = picked + " picked bushes"; p = cd.hits[BaseFinder.BERRY_PICKED].get(0); }
                else if (this.vines.getValue() && cd.count(BaseFinder.VINE) >= 3) { why = cd.count(BaseFinder.VINE) + " long vines"; p = cd.hits[BaseFinder.VINE].get(0); }
                if (why == null) continue;
                l.add(cd);
                this.news(BaseFinder.key(cd.cx >> 2, cd.cz >> 2), why + " at " + cd.centerX() + " " + cd.centerZ());
                out.add(new Mark(cd.centerX(), p.method_10264() + 2, cd.centerZ(), "Long loaded", why, this.color.getArgb(), UiGlyph.of("clock")));
            }
            this.show = l;
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (BaseFinder.ChunkData cd : this.show) {
                d.chunk(cd.cx, cd.cz, 63, BaseFinder.col(this.color.getArgb(), 200), 34);
                this.beam(d, cd.centerX(), 63, cd.centerZ(), this.color.getArgb());
            }
        }
    }

    // =================================================================== Spawner Finder
    public static final class Spawners extends Find {
        private final BooleanSetting only = flag("Only Used Ones", false, "Only spawners a player was already standing at"), trial = flag("Trial Spawners", false, "Also the ones in trial chambers");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFFB45CFF), used = new RgbSetting(EncryptedString.of("Used Color"), 0xFFFF5C5C);
        private final Map<Long, Boolean> worn = new HashMap<>();
        private List<class_2338> show = List.of();
        private static java.lang.reflect.Field delay;

        public Spawners() {
            super("Spawner Finder", "Marks mob spawners and tells which ones somebody already used");
            this.addSettings(this.only, this.trial, this.color, this.used, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags);
        }

        int testCount() { return this.show.size(); }

        int testUsed() { int n = 0; for (class_2338 p : this.show) if (this.worn.getOrDefault(p.method_10063(), false)) n++; return n; }

        private static int waitOf(class_2636 s) {
            try {
                if (delay == null) {
                    for (String n : new String[]{"field_9154", "spawnDelay"}) try { delay = net.minecraft.class_1917.class.getDeclaredField(n); break; } catch (NoSuchFieldException ignored) { }
                    delay.setAccessible(true);
                }
                return delay.getInt(s.method_11390());
            } catch (Throwable t) {
                return 20;
            }
        }

        private String mob(class_2338 p) {
            try {
                class_1297 e = ((class_2636) this.world.method_8321(p)).method_11390().method_8283(this.world, p);
                if (e != null) return BaseSense.words(BaseFinder.entityId(e)) + " spawner";
            } catch (Throwable ignored) { }
            return "Spawner";
        }

        @Override
        void look(List<Mark> out) {
            List<class_2338> l = new ArrayList<>();
            int cx = (int) Math.floor(this.me.method_23317()) >> 4, cz = (int) Math.floor(this.me.method_23321()) >> 4, r = this.reach.getIntValue() >> 4;
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                if (Math.abs(cd.cx - cx) > r || Math.abs(cd.cz - cz) > r) continue;
                Object c = this.world.method_2935().method_2857(cd.cx, cd.cz, net.minecraft.class_2806.field_12803, false);
                if (!(c instanceof class_2818 chunk)) continue;
                for (class_2586 b : chunk.method_12214().values()) {
                    class_2338 p = b.method_11016();
                    boolean tr = b instanceof net.minecraft.class_8961;
                    if (!(b instanceof class_2636) && !(tr && this.trial.getValue())) continue;
                    // its clock stands at 20 until a player comes within 16 blocks for the first time
                    boolean was = this.worn.getOrDefault(p.method_10063(), false);
                    if (!was && b instanceof class_2636 s && Math.hypot(this.away(p.method_10263(), p.method_10260()), p.method_10264() - this.me.method_23318()) > 20) was = waitOf(s) != 20;
                    if (!was) {
                        int torches = 0;
                        for (class_2338 q : cd.hits[BaseFinder.LIGHT_W]) if (q.method_10262(p) < 64) torches++;
                        was = torches > 0;
                    }
                    this.worn.put(p.method_10063(), was);
                    if (this.only.getValue() && !was) continue;
                    l.add(p);
                    String name = tr ? "Trial spawner" : this.mob(p);
                    this.news(p.method_10063(), name + " at " + xyz(p) + (was ? ", somebody was there" : ""));
                    out.add(new Mark(p.method_10263() + 0.5, p.method_10264() + 1.8, p.method_10260() + 0.5, name, was ? "used" : "untouched", (was ? this.used : this.color).getArgb(), UiGlyph.of("cage")));
                }
            }
            this.show = l;
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (class_2338 p : this.show) {
                int c = (this.worn.getOrDefault(p.method_10063(), false) ? this.used : this.color).getArgb();
                d.block(p, BaseFinder.col(c, 230), 60);
                this.beam(d, p.method_10263() + 0.5, p.method_10264() + 1, p.method_10260() + 0.5, c);
            }
        }
    }

    // =================================================================== Portal Finder
    public static final class Portals extends Find {
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFFB050FF);
        private final BooleanSetting other = flag("Show Other Side", true, "Writes the coordinates of the place it leads to in the other dimension");
        private final BooleanSetting empty = flag("Unlit Frames", true, "Obsidian frames without a portal, natural ruins are left out"), gone = flag("Removed Portals", true, "A clean hole in the rock just the size of a portal: somebody took the obsidian with them");
        private List<class_2338> show = List.of();
        private List<int[]> frames = List.of();
        private final Map<Long, List<int[]>> slots = new HashMap<>();
        private final Map<Long, Long> read = new HashMap<>();
        private final List<BaseFinder.ChunkData> queue = new ArrayList<>();
        private class_638 of;

        int testFrames() { return this.frames.size(); }

        int testSlots() { int n = 0; for (List<int[]> l : this.slots.values()) n += l.size(); return n; }

        private boolean rock(class_2338.class_2339 m, int x, int y, int z) { return this.world.method_8320(m.method_10103(x, y, z)).method_26225(); }

        private boolean air(class_2338.class_2339 m, int x, int y, int z) { return this.world.method_8320(m.method_10103(x, y, z)).method_26215(); }

        private void slotsOf(BaseFinder.ChunkData cd) {
            List<int[]> out = new ArrayList<>();
            Object c = this.world.method_2935().method_2857(cd.cx, cd.cz, net.minecraft.class_2806.field_12803, false);
            if (!(c instanceof class_2818 chunk)) return;
            class_2338.class_2339 m = new class_2338.class_2339();
            var secs = chunk.method_12006();
            int x0 = cd.cx << 4, z0 = cd.cz << 4, low = chunk.method_31607();
            for (int i = 0; i < secs.length; i++) {
                if (secs[i].method_38292() || !secs[i].method_19523(class_2680::method_26215)) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    if (!secs[i].method_12254(x, y, z).method_26215() || y > 0 && !secs[i].method_12254(x, y - 1, z).method_26225()) continue;
                    for (int a = 0; a < 2; a++) if (this.slot(m, x0 + x, low + i * 16 + y, z0 + z, 1 - a, a)) out.add(new int[]{x0 + x, low + i * 16 + y, z0 + z, 1 - a});
                }
            }
            this.slots.put(BaseFinder.key(cd.cx, cd.cz), out);
        }

        /** Four wide and five high, stone all around it, and in front of and behind where the frame was. */
        private boolean slot(class_2338.class_2339 m, int x, int y, int z, int ax, int az) {
            for (int h = 0; h < 5; h++) if (!this.rock(m, x - ax, y + h, z - az) || !this.rock(m, x + ax * 4, y + h, z + az * 4)) return false;
            for (int i = 0; i < 4; i++) {
                if (!this.rock(m, x + ax * i, y - 1, z + az * i) || !this.rock(m, x + ax * i, y + 5, z + az * i)) return false;
                for (int h = 0; h < 5; h++) if (!this.air(m, x + ax * i, y + h, z + az * i)) return false;
            }
            int shut = 0;
            for (int i = 0; i < 4; i++) for (int h = 0; h < 5; h++) if (i == 0 || i == 3 || h == 0 || h == 4) for (int s = -1; s <= 1; s += 2) if (this.rock(m, x + ax * i + az * s, y + h, z + az * i + ax * s)) shut++;
            return shut >= 20;
        }

        @Override
        public void onTick(TickEvent event) {
            super.onTick(event);
            if (this.world == null || this.me == null || !this.gone.getValue()) return;
            if (this.of != this.world) { this.of = this.world; this.slots.clear(); this.read.clear(); this.queue.clear(); }
            if (this.queue.isEmpty() && this.me.field_6012 % 20 == 0) {
                for (BaseFinder.ChunkData cd : BaseFinder.all()) { Long was = this.read.get(BaseFinder.key(cd.cx, cd.cz)); if ((was == null || was != cd.scannedAt) && this.away(cd.centerX(), cd.centerZ()) <= this.reach.getValue()) this.queue.add(cd); }
                this.queue.sort(java.util.Comparator.comparingDouble(cd -> -this.away(cd.centerX(), cd.centerZ())));
            }
            long end = hook.utils.Perf.deadline(1.0);
            while (!this.queue.isEmpty() && System.nanoTime() < end) {
                BaseFinder.ChunkData cd = this.queue.remove(this.queue.size() - 1);
                Long was = this.read.put(BaseFinder.key(cd.cx, cd.cz), cd.scannedAt);
                if (was == null || was != cd.scannedAt) this.slotsOf(cd);
            }
        }

        public Portals() {
            super("Portal Finder", "Finds lit portals, frames nobody lit and the hole a removed portal leaves in the rock");
            this.addSettings(this.empty, this.gone, this.color, this.other, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags);
        }

        int testCount() { return this.show.size(); }

        @Override
        void look(List<Mark> out) {
            List<class_2338> all = new ArrayList<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) for (class_2338 p : cd.hits[BaseFinder.PORTAL]) if (this.near(p)) all.add(p);
            this.show = all;
            List<class_2338> done = new ArrayList<>();
            for (class_2338 p : all) {
                boolean same = false;
                for (class_2338 q : done) if (q.method_10262(p) < 500) { same = true; break; }
                if (same) continue;
                done.add(p);
                boolean end = BaseFinder.id(this.world.method_8320(p).method_26204()).equals("end_portal"), nether = BaseFinder.dimension().equals("the_nether");
                String to = end || !this.other.getValue() ? "" : (nether ? "overworld " : "nether ") + (nether ? p.method_10263() * 8 : Math.floorDiv(p.method_10263(), 8)) + " " + (nether ? p.method_10260() * 8 : Math.floorDiv(p.method_10260(), 8));
                this.news(p.method_10063(), (end ? "End portal" : "Nether portal") + " at " + xyz(p) + (to.isEmpty() ? "" : ", " + to));
                out.add(new Mark(p.method_10263() + 0.5, p.method_10264() + 3, p.method_10260() + 0.5, end ? "End portal" : "Nether portal", to, this.color.getArgb(), end ? UiGlyph.of("pearl") : UiGlyph.of("portal")));
            }
            List<int[]> f = new ArrayList<>();
            if (this.empty.getValue()) for (BaseFinder.ChunkData cd : BaseFinder.all()) if (BaseFinder.settled(cd) && !BaseFinder.natural(cd)) for (int[] r : framesOf(cd)) {
                class_2338 p = new class_2338(r[0], r[1], r[2]);
                if (!this.near(p)) continue;
                f.add(new int[]{r[0], r[1], r[2], r[5], r[3], r[4]});
                this.news(p.method_10063(), "Unlit portal at " + xyz(p));
                out.add(new Mark(r[0] + r[5] * r[3] / 2.0, r[1] + r[4] + 1, r[2] + (1 - r[5]) * r[3] / 2.0, "Unlit portal", r[3] + "x" + r[4], this.color.getArgb(), UiGlyph.of("portal")));
            }
            if (this.gone.getValue()) for (List<int[]> l : this.slots.values()) for (int[] r : l) {
                class_2338 p = new class_2338(r[0], r[1], r[2]);
                if (!this.near(p) || BaseFinder.naturalAt(r[0], r[2])) continue;
                f.add(new int[]{r[0], r[1], r[2], r[3], 4, 5});
                this.news(p.method_10063(), "A portal was removed at " + xyz(p));
                out.add(new Mark(r[0] + r[3] * 2, r[1] + 5, r[2] + (1 - r[3]) * 2, "Removed portal", "", this.color.getArgb(), UiGlyph.of("portal")));
            }
            this.frames = f;
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (class_2338 p : this.show) d.block(p, BaseFinder.col(this.color.getArgb(), 230), 60);
            for (int[] r : this.frames) d.box(r[0], r[1], r[2], r[0] + (r[3] == 1 ? r[4] : 1), r[1] + r[5], r[2] + (r[3] == 1 ? 1 : r[4]), BaseFinder.col(this.color.getArgb(), 210), 36);
            for (Mark m : this.marks) this.beam(d, m.px, m.py, m.pz, this.color.getArgb());
        }
    }

    // =================================================================== class_1297 Finder
    public static final class Beings extends Find {
        private final BooleanSetting gear = flag("Player Gear", true, "Mobs that wear or hold things only a player had: somebody died or dropped it there"), carts = flag("Stacked Minecarts", true, "Several minecarts or boats in one spot, used for hidden storage and farms"),
            crowd = flag("Mob Farms", true, "Many monsters packed together"), drops = flag("Item Piles", true, "Many dropped items in one spot");
        private final NumberSetting stack = num("Smallest Stack", 2, 20, 3, 1, "Minecarts or boats in one spot"), many = num("Smallest Crowd", 5, 80, 15, 1, "Monsters in one spot"), pile = num("Smallest Pile", 2, 60, 8, 1, "Dropped items in one spot");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFFFFA25C);

        public Beings() {
            super("Entity Finder", "Finds mobs with player gear, stacked minecarts, mob farms and piles of items");
            this.addSettings(this.gear, this.carts, this.stack, this.crowd, this.many, this.drops, this.pile, this.color, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags);
            SettingVisibility.set(this.stack, this.carts::getValue);
            SettingVisibility.set(this.many, this.crowd::getValue);
            SettingVisibility.set(this.pile, this.drops::getValue);
        }

        String testNames() { StringBuilder b = new StringBuilder(); for (Mark m : this.marks) b.append(m.title).append(' ').append(m.note).append("; "); return b.toString(); }

        @Override
        int every() { return 20; }

        private static final String[] SLOTS = {"MAINHAND", "OFFHAND", "HEAD", "CHEST", "LEGS", "FEET"};

        /** Mobs never spawn with these, and monsters don't drop them either. */
        private static boolean players(String id) {
            return id.startsWith("netherite_") || id.endsWith("shulker_box") || id.endsWith("_pickaxe") || id.endsWith("_hoe") || id.endsWith("_planks")
                || id.startsWith("diamond_") && !id.endsWith("helmet") && !id.endsWith("chestplate") && !id.endsWith("leggings") && !id.endsWith("boots")
                || Set.of("elytra", "turtle_helmet", "mace", "totem_of_undying", "shield", "torch", "cobblestone", "cobbled_deepslate", "obsidian", "end_crystal", "golden_apple", "enchanted_golden_apple", "player_head", "tnt", "chest", "crafting_table", "furnace", "ender_chest", "wind_charge", "firework_rocket").contains(id);
        }

        private static String name(net.minecraft.class_1799 s) { return net.minecraft.class_7923.field_41178.method_10221(s.method_7909()).method_12832(); }

        private static final class Heap {
            final String kind;
            int amount;
            double sumX, sumY, sumZ;

            Heap(String kind) { this.kind = kind; }
        }

        private static void heap(List<Heap> l, class_1297 e, String kind, double wide) {
            Heap at = null;
            for (Heap h : l) if (h.kind.equals(kind) && Math.abs(h.sumX / h.amount - e.method_23317()) < wide && Math.abs(h.sumY / h.amount - e.method_23318()) < wide && Math.abs(h.sumZ / h.amount - e.method_23321()) < wide) { at = h; break; }
            if (at == null) l.add(at = new Heap(kind));
            at.amount++; at.sumX += e.method_23317(); at.sumY += e.method_23318(); at.sumZ += e.method_23321();
        }

        @Override
        void look(List<Mark> out) {
            List<Heap> heaps = new ArrayList<>();
            for (class_1297 e : this.world.method_18112()) {
                if (this.away(e.method_23317(), e.method_23321()) > this.reach.getValue()) continue;
                String id = BaseFinder.entityId(e);
                if (this.carts.getValue() && (id.endsWith("minecart") || id.endsWith("_boat") || id.endsWith("_raft"))) heap(heaps, e, id.endsWith("minecart") ? "minecarts" : "boats", 1.5);
                else if (this.drops.getValue() && id.equals("item")) heap(heaps, e, "items", 4);
                else if (this.crowd.getValue() && e instanceof net.minecraft.class_1569 && !BaseFinder.naturalAt(e.method_23317(), e.method_23321())) heap(heaps, e, "monsters", 5);
                if (!this.gear.getValue() || !(e instanceof class_1308 mob) || BaseFinder.naturalAt(e.method_23317(), e.method_23321())) continue;
                for (String slot : SLOTS) {
                    net.minecraft.class_1799 s = mob.method_6118(net.minecraft.class_1304.valueOf(slot));
                    if (s.method_7960() || !players(name(s))) continue;
                    String what = BaseSense.words(name(s));
                    this.news(e.method_5667().getLeastSignificantBits(), BaseSense.words(id) + " with " + what + " at " + (int) e.method_23317() + " " + (int) e.method_23318() + " " + (int) e.method_23321());
                    out.add(new Mark(e.method_23317(), e.method_23318() + e.method_17682() + 0.5, e.method_23321(), what, BaseSense.words(id), this.color.getArgb(), gear(id)));
                    break;
                }
            }
            for (Heap h : heaps) {
                int least = switch (h.kind) { case "monsters" -> this.many.getIntValue(); case "items" -> this.pile.getIntValue(); default -> this.stack.getIntValue(); };
                if (h.amount < least) continue;
                double x = h.sumX / h.amount, y = h.sumY / h.amount, z = h.sumZ / h.amount;
                String title = switch (h.kind) { case "monsters" -> "Mob farm"; case "items" -> "Item pile"; case "boats" -> "Stacked boats"; default -> "Stacked minecarts"; };
                this.news(BaseFinder.key((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4) * 31 + title.hashCode(), title + " at " + (int) x + " " + (int) y + " " + (int) z + ", " + h.amount + " " + h.kind);
                out.add(new Mark(x, y + 1.5, z, title, h.amount + " " + h.kind, this.color.getArgb(), switch (h.kind) { case "monsters" -> UiGlyph.of("skull"); case "items" -> UiGlyph.of("bag"); case "boats" -> UiGlyph.of("ship"); default -> UiGlyph.of("chest"); }));
            }
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (Mark m : this.marks) {
                d.box(m.px - 0.8, m.py - 2, m.pz - 0.8, m.px + 0.8, m.py - 0.3, m.pz + 0.8, BaseFinder.col(this.color.getArgb(), 210), 30);
                this.beam(d, m.px, m.py, m.pz, this.color.getArgb());
            }
        }
    }

    // =================================================================== Logout Spots
    public static final class Logouts extends Find {
        private final BooleanSetting life = flag("Show Health", true, "How much health they had left"), back = flag("Tell When Back", true, "Writes in the chat when they join again");
        private final NumberSetting stay = num("Keep For", 1, 120, 30, 1, "Minutes a spot stays");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFFFF6B81);

        private static final class Spot {
            java.util.UUID who;
            String name, realm;
            double posX, posY, posZ;
            float hp;
            long at;
        }

        private final Map<java.util.UUID, Spot> seen = new HashMap<>(), spots = new LinkedHashMap<>();
        private Object line;
        private class_638 of;

        public Logouts() {
            super("Logout Spots", "Marks where players near you went offline, they come back in the same place", Category.RENDER);
            this.addSettings(this.life, this.stay, this.color, this.back, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags);
            this.beams.setValue(false);
        }

        int testCount() { return this.spots.size(); }

        String testNames() { StringBuilder b = new StringBuilder(); for (Mark m : this.marks) b.append(m.title).append(' ').append(m.note).append("; "); return b.toString(); }

        @Override
        boolean scans() { return false; }

        @Override
        int every() { return 2; }

        @Override
        public void onDisable() { this.seen.clear(); this.spots.clear(); super.onDisable(); }

        @Override
        void look(List<Mark> out) {
            var tab = this.mc.method_1562();
            if (tab == null) return;
            if (this.line != tab) { this.line = tab; this.spots.clear(); }
            if (this.of != this.world) { this.of = this.world; this.seen.clear(); }
            long now = System.currentTimeMillis();
            for (class_1657 p : this.world.method_18456()) {
                // server figures are not in the player list
                if (p == this.me || tab.method_2871(p.method_5667()) == null) continue;
                Spot s = this.seen.computeIfAbsent(p.method_5667(), u -> new Spot());
                s.who = p.method_5667(); s.name = p.method_5820(); s.realm = BaseFinder.dimension(); s.posX = p.method_23317(); s.posY = p.method_23318(); s.posZ = p.method_23321(); s.hp = p.method_6032(); s.at = now;
            }
            for (var i = this.seen.values().iterator(); i.hasNext(); ) {
                Spot s = i.next();
                if (tab.method_2871(s.who) == null) {
                    i.remove();
                    // the list and the player go within a moment of each other, else they only walked off
                    if (now - s.at > 1500 || s.hp <= 0) continue;
                    this.spots.put(s.who, s);
                    this.news(s.who.getLeastSignificantBits() + s.at, s.name + " logged out at " + (int) Math.floor(s.posX) + " " + (int) Math.floor(s.posY) + " " + (int) Math.floor(s.posZ) + ", " + Math.round(s.hp) + " health");
                } else if (now - s.at > 1500) i.remove();
            }
            for (var i = this.spots.values().iterator(); i.hasNext(); ) {
                Spot s = i.next();
                if (tab.method_2871(s.who) != null) {
                    if (this.back.getValue()) BaseFinder.chat("Logout Spots", s.name + " is back");
                    i.remove();
                    continue;
                }
                if (now - s.at > this.stay.getValue() * 60_000) { i.remove(); continue; }
                if (!s.realm.equals(BaseFinder.dimension()) || this.away(s.posX, s.posZ) > this.reach.getValue()) continue;
                long sec = (now - s.at) / 1000;
                out.add(new Mark(s.posX, s.posY + 2.3, s.posZ, s.name, (this.life.getValue() ? Math.round(s.hp) + " health  " : "") + (sec < 60 ? sec + "s ago" : sec / 60 + "m ago"), this.color.getArgb(), UiGlyph.of("person")));
            }
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (Mark m : this.marks) {
                d.box(m.px - 0.3, m.py - 2.3, m.pz - 0.3, m.px + 0.3, m.py - 0.5, m.pz + 0.3, BaseFinder.col(this.color.getArgb(), 230), 50);
                this.beam(d, m.px, m.py, m.pz, this.color.getArgb());
            }
        }
    }

    // =================================================================== Farm Finder
    public static final class Farms extends Find {
        private final BooleanSetting animals = flag("Animal Pens", true, "Many animals of one kind in a small place"), traders = flag("Villager Halls", true, "Villagers locked in cells"), tech = flag("Redstone", true, "Pistons, observers and hoppers close together"), things = flag("Frames and Stands", true, "Item frames, paintings, armor stands, pets and named mobs");
        private final NumberSetting least = num("Smallest Pen", 4, 40, 10, 1, "Animals that must stand together");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFF7CFFB2);

        public Farms() {
            super("Farm Finder", "Finds animal pens, villager halls, redstone machines and decoration");
            this.addSettings(this.animals, this.least, this.traders, this.tech, this.things, this.color, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags);
            SettingVisibility.set(this.least, this.animals::getValue);
        }

        int testCount() { return this.marks.size(); }

        String testNames() { StringBuilder b = new StringBuilder(); for (Mark m : this.marks) b.append(m.title).append("; "); return b.toString(); }

        @Override
        int every() { return 20; }

        private void put(List<Mark> out, String what, String note, double x, double y, double z, UiGlyph tile) {
            this.news(BaseFinder.key((int) x >> 4, (int) z >> 4) * 31 + what.hashCode(), what + " at " + (int) x + " " + (int) y + " " + (int) z + ", " + note);
            out.add(new Mark(x, y + 2, z, what, note, this.color.getArgb(), tile));
        }

        @Override
        void look(List<Mark> out) {
            List<double[]> pens = new ArrayList<>(); // amount, x, y, z
            List<String> kindsOf = new ArrayList<>();
            Map<String, double[]> halls = new HashMap<>(), odds = new HashMap<>();
            for (class_1297 e : this.world.method_18112()) {
                if (this.away(e.method_23317(), e.method_23321()) > this.reach.getValue()) continue;
                String id = BaseFinder.entityId(e);
                Map<String, double[]> to = null;
                String k = null;
                if (this.animals.getValue() && e instanceof net.minecraft.class_1429) {
                    int at = -1;
                    for (int i = 0; i < pens.size() && at < 0; i++) { double[] v = pens.get(i); if (kindsOf.get(i).equals(id) && Math.hypot(v[1] / v[0] - e.method_23317(), v[3] / v[0] - e.method_23321()) < 9) at = i; }
                    if (at < 0) { at = pens.size(); pens.add(new double[4]); kindsOf.add(id); }
                    double[] v = pens.get(at);
                    v[0]++; v[1] += e.method_23317(); v[2] += e.method_23318(); v[3] += e.method_23321();
                }
                if (this.traders.getValue() && id.equals("villager") && BaseFinder.enclosed(e) && !BaseFinder.naturalAt(e.method_23317(), e.method_23321())) { to = halls; k = "v/" + BaseFinder.key((int) Math.floor(e.method_23317()) >> 4, (int) Math.floor(e.method_23321()) >> 4); }
                else if (this.things.getValue() && entityClue(e) >= 0) { to = odds; k = "o/" + BaseFinder.key((int) Math.floor(e.method_23317()) >> 4, (int) Math.floor(e.method_23321()) >> 4); }
                if (to == null) continue;
                double[] v = to.computeIfAbsent(k, x -> new double[4]);
                v[0]++; v[1] += e.method_23317(); v[2] += e.method_23318(); v[3] += e.method_23321();
            }
            for (int i = 0; i < pens.size(); i++) { double[] v = pens.get(i); if (v[0] >= this.least.getValue()) this.put(out, "Animal pen", (int) v[0] + " " + kindsOf.get(i).replace('_', ' '), v[1] / v[0], v[2] / v[0], v[3] / v[0], UiGlyph.of("paw")); }
            halls.forEach((k, v) -> { if (v[0] >= 2) this.put(out, "Villager hall", (int) v[0] + " villagers", v[1] / v[0], v[2] / v[0], v[3] / v[0], UiGlyph.of("villager")); });
            odds.forEach((k, v) -> this.put(out, "Decoration", (int) v[0] + " frames, stands or pets", v[1] / v[0], v[2] / v[0], v[3] / v[0], UiGlyph.of("frame")));
            if (this.tech.getValue()) for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                if (this.away(cd.centerX(), cd.centerZ()) > this.reach.getValue() || !BaseFinder.settled(cd)) continue;
                int n = 0;
                double x = 0, y = 0, z = 0;
                Set<String> kinds = new HashSet<>();
                for (int kind : new int[]{BaseFinder.BASE, BaseFinder.BASE_W, BaseFinder.STORAGE, BaseFinder.STORAGE_W}) for (class_2338 p : cd.hits[kind]) {
                    String id = BaseFinder.id(this.world.method_8320(p).method_26204());
                    if (!TECH.contains(id)) continue;
                    kinds.add(id);
                    n++; x += p.method_10263(); y += p.method_10264(); z += p.method_10260();
                }
                if (n >= 8 && kinds.size() >= 2 && !BaseFinder.natural(cd)) this.put(out, "Machine", n + " redstone parts", x / n, y / n, z / n, UiGlyph.of("piston"));
            }
        }

        private static final Set<String> TECH = Set.of("piston", "sticky_piston", "observer", "hopper", "comparator", "repeater", "redstone_wire", "dropper", "dispenser", "crafter", "slime_block", "honey_block", "powered_rail", "detector_rail", "redstone_block", "daylight_detector", "target", "note_block");

        @Override
        void shapes(BaseFinder.Draw d) {
            for (Mark m : this.marks) {
                d.box(m.px - 2.5, m.py - 3, m.pz - 2.5, m.px + 2.5, m.py - 0.5, m.pz + 2.5, BaseFinder.col(this.color.getArgb(), 200), 24);
                this.beam(d, m.px, m.py, m.pz, this.color.getArgb());
            }
        }
    }

    // =================================================================== Placed Blocks
    public static final class Placed extends Find {
        private final BooleanSetting turned = flag("Turned Deepslate", true, "Deepslate lying on its side was placed by a player, nature always sets it upright"), blocks = flag("Player Blocks Underground", true, "Glass, concrete, anvils and other blocks that never generate, below the ground");
        private final RgbSetting color = new RgbSetting(EncryptedString.of("Color"), 0xFF5CE1E6);
        private List<class_2338> show = List.of();

        public Placed() {
            super("Placed Blocks", "Finds single blocks underground that only a player can have put there");
            this.addSettings(this.turned, this.blocks, this.color, this.reach, this.beams, this.tags, this.lines, this.tell, this.sound);
            this.moreSettings(this.lines, this.tags);
        }

        int testCount() { return this.show.size(); }

        @Override
        int every() { return 20; }

        @Override
        void look(List<Mark> out) {
            List<class_2338> l = new ArrayList<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                if (this.away(cd.centerX(), cd.centerZ()) > this.reach.getValue()) continue;
                int n = l.size();
                if (this.turned.getValue()) l.addAll(cd.hits[BaseFinder.TURNED]);
                if (this.blocks.getValue()) for (class_2338 p : cd.hits[BaseFinder.BASE]) if (BaseFinder.skyLight(p) == 0 && p.method_10264() < 50) l.add(p);
                if (l.size() == n) continue;
                class_2338 p = l.get(n);
                String what = l.size() - n == 1 ? BaseSense.words(BaseFinder.id(this.world.method_8320(p).method_26204())) : (l.size() - n) + " placed blocks";
                this.news(BaseFinder.key(cd.cx, cd.cz), what + " at " + xyz(p));
                out.add(new Mark(p.method_10263() + 0.5, p.method_10264() + 1.7, p.method_10260() + 0.5, what, "", this.color.getArgb(), UiGlyph.of("ore")));
            }
            this.show = l;
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            for (class_2338 p : this.show) d.block(p, BaseFinder.col(this.color.getArgb(), 230), 60);
            for (Mark m : this.marks) this.beam(d, m.px, m.py, m.pz, this.color.getArgb());
        }
    }

    // =================================================================== Base Map
    public static final class BaseMap extends Module {
        private final NumberSetting chunks = num("Chunks", 4, 32, 14, 1, "How many chunks the map shows in every direction"), size = num("Size", 120, 480, 230, 10, "How big the map is"),
            posX = num("Left to Right", 0, 100, 1, 1, "Where it sits on the screen"), posY = num("Top to Bottom", 0, 100, 30, 1, "Where it sits on the screen"), dark = num("Background", 0, 100, 70, 5, "How dark the background is");
        private final BooleanSetting trail = flag("Visited Chunks", true, "Colors chunks players were in before"), live = flag("Activity", true, "Blinks where something happens right now"), people = flag("Players", true, "Players you can see"), coords = flag("Coordinates", true, "Your position under the map");

        public BaseMap() {
            super(EncryptedString.of("Base Map"), EncryptedString.of("A small map that shows bases, visited chunks, activity and players around you"), -1, Category.DONUT);
            this.addSettings(this.chunks, this.size, this.posX, this.posY, this.dark, this.trail, this.live, this.people, this.coords);
        }

        @EventListener
        public void onTick(TickEvent event) {
            if (this.mc.field_1687 == null || this.mc.field_1724 == null) return;
            BaseFinder.tick(true);
            BaseSense.tick();
            bases();
        }

        @EventListener
        public void onPacket(PacketReceiveEvent event) { BaseSense.packet(event.packet); }

        @EventListener
        public void onRender2D(Render2DEvent event) {
            class_746 me = this.mc.field_1724;
            if (me == null || this.mc.field_1690.field_1842) return;
            net.minecraft.class_1041 w = this.mc.method_22683();
            int ww = w.method_4489(), wh = w.method_4506();
            float gui = Math.max(1.0f, (float) w.method_4495()), u = Math.max(0.6f, wh / 1080.0f), s = this.size.getIntValue() * u, foot = this.coords.getValue() ? 22 * u : 0;
            float x = (float) ((ww - s) * this.posX.getValue() / 100.0), y = (float) ((wh - s - foot) * this.posY.getValue() / 100.0);
            int r = this.chunks.getIntValue();
            float pad = 7 * u, cell = (s - pad * 2) / (r * 2 + 1), mx = x + s / 2, my = y + s / 2;
            double px = me.method_23317(), pz = me.method_23321();
            int cx = (int) Math.floor(px) >> 4, cz = (int) Math.floor(pz) >> 4;
            float ox = (float) ((px - (cx << 4) - 8) / 16.0) * cell, oz = (float) ((pz - (cz << 4) - 8) / 16.0) * cell;
            event.context.method_51448().pushMatrix();
            event.context.method_51448().scale(1.0f / gui, 1.0f / gui);
            try {
                MinecraftUiRenderer ui = new MinecraftUiRenderer(event.context, gui);
                ui.round(x, y, s, s + foot, 14 * u, (int) (this.dark.getValue() * 2.55) << 24 | 0x0C0D11);
                ui.outline(x, y, s, s + foot, 14 * u, Math.max(1.0f, u), 0x26FFFFFF);
                ui.pushClip(x + pad, y + pad, s - pad * 2, s - pad * 2);
                boolean ages = this.trail.getValue() && !BaseSense.agesUseless();
                for (int dz = -r - 1; dz <= r + 1; dz++) {
                    int from = -r - 1, last = 0;
                    int y1 = Math.round(my + (dz - 0.5f) * cell - oz), y2 = Math.round(my + (dz + 0.5f) * cell - oz);
                    for (int dx = -r - 1; dx <= r + 2; dx++) {
                        int c = dx == r + 2 ? 0 : this.tint(cx + dx, cz + dz, ages);
                        if (dx > -r - 1 && c == last) continue;
                        if (last != 0) {
                            int x1 = Math.round(mx + (from - 0.5f) * cell - ox), x2 = Math.round(mx + (dx - 0.5f) * cell - ox);
                            ui.rect(x1, y1, x2 - x1, y2 - y1, last);
                        }
                        from = dx;
                        last = c;
                    }
                }
                for (Base b : BASES) if (b.sure >= 55) {
                    float bx = mx + (float) ((b.px - px) / 16) * cell, by = my + (float) ((b.pz - pz) / 16) * cell;
                    ui.glow(bx, by, 16 * u, heat(b.sure) & 0xFFFFFF | 0x60000000);
                    ui.circle(bx, by, 4.5f * u, heat(b.sure));
                }
                if (this.live.getValue()) for (BaseSense.Ping p : BaseSense.pings()) {
                    if (p.age() > 30_000) continue;
                    float t = p.age() % 1000 / 1000f;
                    ui.circle(mx + (float) ((p.place().field_1352 - px) / 16) * cell, my + (float) ((p.place().field_1350 - pz) / 16) * cell, (2 + 5 * t) * u, Activity.tint(p.sort()) & 0xFFFFFF | (int) (200 * (1 - t)) << 24);
                }
                if (this.people.getValue()) for (class_1657 p : this.mc.field_1687.method_18456()) if (p != me) ui.circle(mx + (float) ((p.method_23317() - px) / 16) * cell, my + (float) ((p.method_23321() - pz) / 16) * cell, 3 * u, 0xFFFFFFFF);
                double yaw = Math.toRadians(me.method_36454());
                for (int i = 2; i <= 6; i++) ui.circle(mx - (float) Math.sin(yaw) * i * 2 * u, my + (float) Math.cos(yaw) * i * 2 * u, 1.2f * u, UiPalette.accent(1.0f));
                ui.circle(mx, my, 3.4f * u, UiPalette.accent(1.0f));
                ui.popClip();
                ui.textCentered("N", mx, y + 6 * u, 10 * u, 1, 0xB0FFFFFF);
                if (foot > 0) ui.textCentered((int) Math.floor(px) + "  " + (int) Math.floor(pz), mx, y + s + 1 * u, 12 * u, 0, 0xD8FFFFFF);
            } finally {
                event.context.method_51448().popMatrix();
            }
        }

        private int tint(int cx, int cz, boolean ages) {
            if (BaseFinder.get(cx, cz) == null) return 0;
            int s = sumOf(cx, cz);
            if (s >= 25) return heat((int) Math.round(100 * (1 - Math.exp(-s / 42.0)))) & 0xFFFFFF | 0xB0000000;
            int a = ages ? BaseSense.ageOf(cx, cz) : 0;
            return a < 0 ? 0x403DDC84 : a > 0 ? 0x26FF4D5E : 0x14FFFFFF;
        }
    }

    // =================================================================== Storage ESP
    public static final class Storage extends Find {
        private final Map<String, BooleanSetting> on = new LinkedHashMap<>();
        private final Map<String, RgbSetting> tint = new LinkedHashMap<>();
        private final BooleanSetting hidden = flag("Hidden Ones Too", true, "Also containers the server hides behind stone");
        private final NumberSetting fill = num("Fill", 0, 160, 50, 5, "How solid the boxes are");
        private Map<class_2338, String> show = Map.of();

        public Storage() {
            super("Storage ESP", "Shows chests, shulkers, barrels and other containers through walls", Category.RENDER);
            this.kind("Chests", true, 0xFFFFB84D);
            this.kind("Trapped Chests", true, 0xFFFF6B4D);
            this.kind("Barrels", true, 0xFFC98A4B);
            this.kind("Shulker Boxes", true, 0xFFD46BFF);
            this.kind("Ender Chests", true, 0xFF4DE3C1);
            this.kind("Hoppers", false, 0xFF9AA4B2);
            this.kind("Furnaces", false, 0xFF8FA3FF);
            this.kind("Other", false, 0xFFE6E6E6);
            this.addSettings(this.hidden, this.fill, this.reach, this.lines);
            this.reach.getValue(160.0);
            this.tell.setValue(false);
        }

        private void kind(String name, boolean start, int argb) {
            BooleanSetting b = flag(name, start, "Marks " + name.toLowerCase(java.util.Locale.ROOT));
            RgbSetting c = new RgbSetting(EncryptedString.of(name + " Color"), argb);
            this.on.put(name, b);
            this.tint.put(name, c);
            this.addSettings(b, c);
            SettingVisibility.set(c, b::getValue);
        }

        static String kindOf(String id) {
            if (id.endsWith("shulker_box")) return "Shulker Boxes";
            if (id.equals("ender_chest")) return "Ender Chests";
            if (id.equals("trapped_chest")) return "Trapped Chests";
            if (id.endsWith("chest")) return "Chests";
            if (id.equals("barrel")) return "Barrels";
            if (id.equals("hopper")) return "Hoppers";
            if (id.equals("furnace") || id.equals("blast_furnace") || id.equals("smoker")) return "Furnaces";
            if (Set.of("dropper", "dispenser", "crafter", "brewing_stand", "chiseled_bookshelf", "decorated_pot", "jukebox", "shelf").contains(id)) return "Other";
            return null;
        }

        int testCount() { return this.show.size(); }

        @Override
        void look(List<Mark> out) {
            Map<class_2338, String> l = new HashMap<>();
            int cx = (int) Math.floor(this.me.method_23317()) >> 4, cz = (int) Math.floor(this.me.method_23321()) >> 4, r = (this.reach.getIntValue() >> 4) + 1;
            for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
                Object c = this.world.method_2935().method_2857(x, z, net.minecraft.class_2806.field_12803, false);
                if (!(c instanceof class_2818 chunk)) continue;
                for (class_2586 b : chunk.method_12214().values()) {
                    String k = kindOf(BaseFinder.id(b.method_11010().method_26204()));
                    if (k != null && this.on.get(k).getValue() && this.near(b.method_11016())) l.put(b.method_11016(), k);
                }
            }
            if (this.hidden.getValue()) for (BaseSense.Hidden h : BaseSense.hidden()) {
                String k = kindOf(h.type());
                if (k != null && this.on.get(k).getValue() && this.near(h.place())) l.put(h.place(), k);
            }
            this.show = l;
        }

        @Override
        void shapes(BaseFinder.Draw d) {
            d.soft();
            for (Map.Entry<class_2338, String> e : this.show.entrySet()) {
                int c = this.tint.get(e.getValue()).getArgb();
                d.block(e.getKey(), BaseFinder.col(c, 230), this.fill.getIntValue());
                if (this.lines.getValue()) d.tracer(new class_243(e.getKey().method_10263() + 0.5, e.getKey().method_10264() + 0.5, e.getKey().method_10260() + 0.5), BaseFinder.col(c, 220));
            }
        }
    }
}
