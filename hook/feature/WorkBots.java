package hook.feature;

import hook.module.setting.BooleanSetting;
import hook.module.setting.ButtonSetting;
import hook.module.setting.ItemSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.SettingVisibility;
import hook.utils.EncryptedString;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2863;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1646;
import net.minecraft.class_3852;
import net.minecraft.class_1713;
import net.minecraft.class_1728;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1914;
import net.minecraft.class_2680;
import net.minecraft.class_3965;
import net.minecraft.class_239;
import net.minecraft.class_243;

/** The bots that work for you: Area Miner, Ore Miner, Tree Farmer, class_1646 Trader. */
public final class WorkBots {
    private WorkBots() {
    }

    // =================================================================== Area Miner
    public static final class AreaMiner extends Bot {
        private final NumberSetting width = num("Width", 1, 64, 8, 1, "Blocks from left to right");
        private final NumberSetting length = num("Length", 1, 64, 8, 1, "Blocks in front of you");
        private final NumberSetting height = num("Height", 0, 32, 2, 1, "Blocks upwards from the floor you stand on");
        private final NumberSetting depth = num("Depth", 0, 128, 0, 1, "Blocks down into the ground");
        private final BooleanSetting store = flag("Fill Chests", true, "Brings the blocks to the nearest chest when your inventory is full. Without a chest the bot stops");
        private final BooleanSetting liquids = flag("Avoid Liquids", true, "Leaves blocks next to water and lava alone");
        private final BooleanSetting show = flag("Show Area", true, "Draws the area");
        private class_2338 one, two, low, high, target;
        private int layer, total, broken, round, tries;
        private final Map<Long, Integer> skipped = new HashMap<>();

        public AreaMiner() {
            super("Area Miner", "Digs out a whole area, layer by layer, and brings the blocks to your chests", class_1802.field_8250, true);
            ButtonSetting a = new ButtonSetting(EncryptedString.of("Set First Corner"), () -> this.one = this.corner("First")), b = new ButtonSetting(EncryptedString.of("Set Second Corner"), () -> this.two = this.corner("Second")),
                c = new ButtonSetting(EncryptedString.of("Forget Corners"), () -> { this.one = this.two = null; this.say("Corners forgotten, the sizes count again"); });
            a.setDescription(EncryptedString.of("The block you look at. With two corners the sizes above are not used"));
            b.setDescription(EncryptedString.of("The opposite corner, the block you look at"));
            this.settings(this.width, this.length, this.height, this.depth, a, b, c, this.store, this.liquids, this.show);
        }

        private class_2338 corner(String which) {
            class_2338 p = this.mc.field_1765 instanceof class_3965 h && h.method_17783() == class_239.class_240.field_1332 ? h.method_17777() : null;
            this.say(p == null ? "Look at a block first" : which + " corner: " + xyz(p));
            return p;
        }

        /** Self-test. */
        void testArea(class_2338 a, class_2338 b) { this.one = a; this.two = b; }

        String testState() { return this.broken + "/" + this.total + " layer " + this.layer + " target " + (this.target == null ? "-" : xyz(this.target) + " sight " + (this.sight(this.eye(), this.target) != null)) + " " + this.doing; }

        @Override
        void begin() {
            class_2338 a = this.one, b = this.two;
            if (a == null || b == null) {
                class_2350 f = this.me.method_5735(), r = f.method_10170();
                class_2338 s = side(this.feet(), f);
                int w = this.width.getIntValue(), l = this.length.getIntValue() - 1, left = (w - 1) / 2;
                a = shift(s, -r.method_10148() * left, -this.depth.getIntValue(), -r.method_10165() * left);
                b = shift(s, r.method_10148() * (w - 1 - left) + f.method_10148() * l, this.height.getIntValue() - 1, r.method_10165() * (w - 1 - left) + f.method_10165() * l);
            }
            this.low = new class_2338(Math.min(bx(a), bx(b)), Math.min(by(a), by(b)), Math.min(bz(a), bz(b)));
            this.high = new class_2338(Math.max(bx(a), bx(b)), Math.max(by(a), by(b)), Math.max(bz(a), bz(b)));
            this.layer = by(this.high);
            this.slabAt = -100;
            this.broken = this.total = this.round = 0;
            this.target = null;
            this.skipped.clear();
            if ((long) (bx(this.high) - bx(this.low) + 1) * (by(this.high) - by(this.low) + 1) * (bz(this.high) - bz(this.low) + 1) > 1_000_000) {
                this.quit("That area is too big, one million blocks is the most");
                return;
            }
            for (int y = by(this.low); y <= by(this.high); y++) this.total += this.open(y).size();
            if (this.total == 0) this.quit("There is nothing to mine in this area");
        }

        private List<class_2338> open(int y) {
            List<class_2338> out = new ArrayList<>();
            for (int x = bx(this.low); x <= bx(this.high); x++) for (int z = bz(this.low); z <= bz(this.high); z++) {
                class_2338 p = new class_2338(x, y, z);
                if (this.minable(p) && !(this.liquids.getValue() && SbWorld.liquidBeside(this.world, p))) out.add(p);
            }
            return out;
        }

        /** Room for the way only inside the area. */
        @Override
        boolean mayDig(class_2338 p) {
            return this.unloading || bx(p) >= bx(this.low) && bx(p) <= bx(this.high) && by(p) >= by(this.low) && by(p) <= by(this.high) && bz(p) >= bz(this.low) && bz(p) <= bz(this.high);
        }

        /** Breaking the block we stand on would drop us into a cave. */
        private boolean trap(class_2338 p) {
            if (!p.equals(side(this.feet(), class_2350.field_11033))) return false;
            for (int i = 1; i <= 4; i++) if (!this.see(shift(p, 0, -i, 0)).method_26220(this.world, shift(p, 0, -i, 0)).method_1110()) return false;
            return true;
        }

        /** What is left of the three layers we work on, looked up again every two seconds (sand falls, others build). */
        private List<class_2338> slab = new ArrayList<>();
        private int slabAt = -100;

        private class_2338 pick() {
            while (this.layer >= by(this.low)) {
                if (this.now - this.slabAt > 40) {
                    this.slab = new ArrayList<>();
                    for (int y = this.layer; y > this.layer - 3 && y >= by(this.low); y--) this.slab.addAll(this.open(y));
                    this.slabAt = this.now;
                }
                this.slab.removeIf(p -> !this.minable(p));
                List<class_2338> all = new ArrayList<>(this.slab);
                all.removeIf(p -> this.skipped.getOrDefault(keyOf(p), 0) > this.now);
                if (!all.isEmpty()) {
                    class_2338 best = null, under = side(this.feet(), class_2350.field_11033);
                    double least = 1.0e9;
                    class_243 e = this.eye();
                    for (class_2338 p : all) {
                        double d = dist(mid(p), e) + (p.equals(under) ? 5 : by(p) < by(under) + 1 ? 1.5 : 0) - by(p) * 0.2;
                        // what is in reach already comes first, no steps in between
                        if (d < least) { least = d; best = p; }
                    }
                    return best;
                }
                this.layer -= 3;
                this.slabAt = -100;
            }
            return null;
        }

        @Override
        void work() {
            if (this.unloading || this.packed()) {
                if (!this.unloading && !this.store.getValue()) { this.quit("Your inventory is full"); return; }
                if (!this.unload() && this.packed()) this.quit("Your inventory is full and there is no chest with room close by");
                return;
            }
            if (this.climbing()) return;
            if (this.target == null) {
                this.target = this.pick();
                this.tries = 0;
                if (this.target == null) {
                    // what fell down or was out of reach before gets a second look
                    if (this.round++ < 2) { this.layer = by(this.high); this.slabAt = -100; this.skipped.clear(); return; }
                    this.quit("Done, " + this.broken + " blocks mined");
                    return;
                }
            }
            this.doing = "Mining, " + this.broken + " of " + Math.max(this.total, this.broken) + " blocks";
            int r = this.trap(this.target) ? -1 : this.mine(this.target);
            if (r == 1) {
                this.broken++;
                this.target = null;
                // straight on with the next one in the same tick
                this.target = this.pick();
                if (this.target != null && !this.trap(this.target)) this.mine(this.target);
            } else if (r == -2) {
                this.quit("No tool for " + idOf(this.see(this.target)).replace('_', ' '));
            } else if (r == -1) {
                class_2338 t = this.target;
                Walk w = this.walk(t, f -> !f.equals(t) && !side(f, class_2350.field_11033).equals(t) && dist(eyeAt(f), mid(t)) < 4.9 && this.sight(eyeAt(f), t) != null, t, true, false);
                if (w == Walk.NONE || w == Walk.THERE && ++this.tries > 10) {
                    this.skipped.put(keyOf(t), this.now + 1200);
                    this.target = null;
                }
            }
        }

        @Override
        boolean paints() { return this.show.getValue() && this.low != null; }

        @Override
        void paint(BaseFinder.Draw d) {
            int c = UiPalette.accent(1.0f);
            d.box(bx(this.low), by(this.low), bz(this.low), bx(this.high) + 1, by(this.high) + 1, bz(this.high) + 1, new Color(c), 18);
            if (this.target != null) d.block(this.target, new Color(c), 70);
        }
    }

    // =================================================================== Ore Miner
    public static final class OreMiner extends Bot {
        public enum Ore { Valuable, Diamond, AncientDebris, Gold, Iron, Emerald, Lapis, Redstone, Copper, Coal }

        private final ModeSetting<Ore> ore = new ModeSetting<>(EncryptedString.of("Ore"), Ore.Valuable, Ore.class).setDescription(EncryptedString.of("What to look for. Valuable: diamonds, emeralds, gold and ancient debris"));
        private final NumberSetting range = num("Search Range", 8, 64, 32, 4, "How far around you it looks for ores");
        private final BooleanSetting exposed = flag("Only Visible Ores", true, "Only ores that touch air. Servers that hide ores send fake ones inside the stone");
        private final BooleanSetting tunnel = flag("Dig Tunnels", true, "Digs a tunnel in the direction you look when there is no ore around");
        private final BooleanSetting pick = flag("Collect Drops", true, "Walks over what dropped");
        private final BooleanSetting store = flag("Fill Chests", true, "Brings the ores to the nearest chest when your inventory is full");
        private Scan scan;
        private class_2338 target, start;
        private class_2350 dir;
        private int found, far, lane, fails;
        private final Set<Long> skipped = new HashSet<>();

        public OreMiner() {
            super("Ore Miner", "Finds ores around you, digs to them and brings them home", class_1802.field_8377, true);
            this.settings(this.ore, this.range, this.exposed, this.tunnel, this.pick, this.store);
        }

        void testRange(int r) { this.range.getValue(r); }

        String testState() { return this.found + " ores, " + this.doing; }

        private static boolean fits(String id, Ore o) {
            return switch (o) {
                case AncientDebris -> id.equals("ancient_debris");
                case Valuable -> id.equals("ancient_debris") || id.endsWith("diamond_ore") || id.endsWith("emerald_ore") || id.endsWith("gold_ore");
                case Gold -> id.endsWith("gold_ore");
                default -> id.endsWith(o.name().toLowerCase(java.util.Locale.ROOT) + "_ore");
            };
        }

        @Override
        void begin() {
            Ore o = (Ore) this.ore.getValue();
            Map<Object, Boolean> known = new HashMap<>();
            this.scan = new Scan(s -> known.computeIfAbsent(s.method_26204(), b -> fits(idOf(s), o)));
            this.target = null;
            this.start = this.feet();
            this.dir = this.me.method_5735();
            this.found = this.far = this.lane = this.fails = 0;
            this.skipped.clear();
        }

        private boolean open(class_2338 p) {
            for (class_2350 d : class_2350.values()) if (!this.see(side(p, d)).method_26225()) return true;
            return false;
        }

        @Override
        void work() {
            if (this.unloading || this.packed()) {
                if (!this.unloading && !this.store.getValue()) { this.quit("Your inventory is full"); return; }
                if (!this.unload() && this.packed()) this.quit("Your inventory is full and there is no chest with room close by");
                return;
            }
            int r = this.range.getIntValue();
            this.scan.look(r, 40);
            if (this.climbing()) return;
            if (this.target != null && !this.scan.want.test(this.see(this.target))) {
                this.found++;
                this.target = null;
            }
            if (this.target == null) {
                if (this.pick.getValue() && this.collect(7, s -> !blank(s) && !filler(s))) { this.doing = "Collecting, " + this.found + " ores mined"; return; }
                this.target = this.nearest(this.scan.hits, r, p -> !this.skipped.contains(keyOf(p)) && this.scan.want.test(this.see(p)) && this.minable(p) && !SbWorld.liquidBeside(this.world, p) && (!this.exposed.getValue() || this.open(p)));
            }
            if (this.target != null) {
                class_2338 t = this.target;
                this.doing = "Mining " + idOf(this.see(t)).replace("deepslate_", "").replace('_', ' ') + ", " + this.found + " ores so far";
                int m = this.mine(t);
                if (m == -2) this.quit("You need a better pickaxe for " + idOf(this.see(t)).replace('_', ' '));
                else if (m == -1) {
                    Walk w = this.reach(t, true);
                    if (w == Walk.NONE || w == Walk.THERE && ++this.fails > 20) {
                        this.skipped.add(keyOf(t));
                        this.target = null;
                        this.fails = 0;
                    }
                }
                return;
            }
            if (!this.scan.ready) { this.doing = "Looking for ores"; return; }
            if (!this.tunnel.getValue()) { this.doing = "No ore around, " + this.found + " mined"; return; }
            // a straight tunnel at our height, the next stop is always 6 blocks ahead
            this.doing = "Digging a tunnel, " + this.found + " ores so far";
            if (!this.has(s -> !blank(s) && s.method_31573(net.minecraft.class_3489.field_42614) && lifeLeft(s) > this.saveTool())) { this.quit("No pickaxe left"); return; }
            class_2350 away = this.dir.method_10170();
            class_2338 stop = shift(this.start, this.dir.method_10148() * this.far + away.method_10148() * this.lane, 0, this.dir.method_10165() * this.far + away.method_10165() * this.lane);
            Walk w = this.walk(stop, f -> f.equals(stop) || Math.abs(bx(f) - bx(stop)) + Math.abs(bz(f) - bz(stop)) <= 1 && Math.abs(by(f) - by(stop)) <= 1, stop, true, false);
            if (w == Walk.THERE) { this.far += 6; this.fails = 0; }
            else if (w == Walk.NONE) {
                // lava, water or a hole ahead: a bit to the side, after a few tries another direction
                this.lane += 5;
                if (++this.fails % 4 == 0) { this.dir = this.dir.method_10170(); this.start = this.feet(); this.far = 6; this.lane = 0; }
                if (this.fails > 16) this.quit("No safe way on from here");
            }
        }

        @Override
        boolean paints() { return this.target != null; }

        @Override
        void paint(BaseFinder.Draw d) {
            class_2338 t = this.target;
            if (t != null) d.block(t, new Color(UiPalette.accent(1.0f)), 60);
        }
    }

    // =================================================================== Tree Farmer
    public static final class TreeFarmer extends Bot {
        public enum Wood { Any, Oak, Spruce, Birch, Jungle, Acacia, DarkOak, Cherry, PaleOak, Mangrove }

        private final ModeSetting<Wood> wood = new ModeSetting<>(EncryptedString.of("Wood"), Wood.Any, Wood.class).setDescription(EncryptedString.of("Which trees it cuts"));
        private final NumberSetting range = num("Range", 8, 64, 24, 4, "How far around you it looks for trees");
        private final BooleanSetting replant = flag("Replant", true, "Plants a sapling where the tree stood");
        private final BooleanSetting pick = flag("Collect Drops", true, "Picks up wood, saplings and apples");
        private final BooleanSetting meal = flag("Bone Meal", false, "Uses bone meal on the saplings it planted");
        private final BooleanSetting store = flag("Fill Chests", true, "Brings the wood to the nearest chest when your inventory is full");
        private Scan scan;
        private final List<class_2338> tree = new ArrayList<>(), plant = new ArrayList<>(), planted = new ArrayList<>();
        private final Set<Long> skipped = new HashSet<>();
        private String kind = "";
        private int cut, tries, resting, calm;

        public TreeFarmer() {
            super("Tree Farmer", "Cuts trees, collects the wood and plants new ones", class_1802.field_8556, true);
            this.settings(this.wood, this.range, this.replant, this.pick, this.meal, this.store);
        }

        String testState() { return this.cut + " trees, " + this.doing; }

        private static boolean log(class_2680 s) {
            String id = idOf(s);
            return id.endsWith("_log") && !id.startsWith("stripped");
        }

        @Override
        void begin() {
            this.scan = new Scan(TreeFarmer::log);
            this.tree.clear();
            this.plant.clear();
            this.planted.clear();
            this.skipped.clear();
            this.cut = this.tries = this.resting = 0;
        }

        @Override
        boolean mayDig(class_2338 p) {
            String id = idOf(this.see(p));
            return this.unloading ? id.endsWith("_leaves") : id.endsWith("_leaves") || id.endsWith("_log");
        }

        private static String saplingOf(String wood) { return wood.equals("mangrove") ? "mangrove_propagule" : wood + "_sapling"; }

        /** The whole tree a log belongs to. Empty when it is part of a building (no leaves on it). */
        private void whole(class_2338 root) {
            this.tree.clear();
            String id = idOf(this.see(root));
            ArrayDeque<class_2338> todo = new ArrayDeque<>(List.of(root));
            Set<Long> seen = new HashSet<>(Set.of(keyOf(root)));
            boolean leaves = false;
            while (!todo.isEmpty() && this.tree.size() < 220) {
                class_2338 p = todo.poll();
                this.tree.add(p);
                for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                    class_2338 q = shift(p, x, y, z);
                    String is = idOf(this.see(q));
                    if (is.endsWith("_leaves")) leaves |= !this.see(q).method_11656().entrySet().stream().anyMatch(e -> e.getKey().method_11899().equals("persistent") && Boolean.TRUE.equals(e.getValue()));
                    if (is.equals(id) && Math.abs(bx(q) - bx(root)) < 9 && Math.abs(bz(q) - bz(root)) < 9 && seen.add(keyOf(q))) todo.add(q);
                }
            }
            for (long k : seen) this.skipped.add(k);
            if (!leaves) this.tree.clear();
        }

        private boolean soil(class_2338 p) { return this.see(p).method_26164(net.minecraft.class_3481.field_29822); }

        @Override
        void work() {
            if (this.unloading || this.packed()) {
                if (!this.unloading && !this.store.getValue()) { this.quit("Your inventory is full"); return; }
                if (!this.unload() && this.packed()) this.quit("Your inventory is full and there is no chest with room close by");
                return;
            }
            this.scan.look(this.range.getIntValue(), 30);
            this.tree.removeIf(p -> !log(this.see(p)));
            if (this.climbing()) return;
            if (!this.tree.isEmpty()) { this.cutTree(); return; }
            if (this.calm > 0) {
                // the last logs still fall
                this.calm--;
                this.doing = "Collecting";
                if (this.pick.getValue() && this.collect(10, this::mine)) { this.calm = Math.max(this.calm, 10); return; }
                if (this.calm > 0) return;
            }
            if (!this.plant.isEmpty()) { this.replantTree(); return; }
            if (this.pick.getValue() && this.collect(12, this::mine)) { this.doing = "Collecting"; return; }
            if (this.meal.getValue() && this.grow()) return;
            String only = this.wood.isMode(Wood.Any) ? "" : this.wood.getValue().name().replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT) + "_log";
            class_2338 root = this.nearest(this.scan.hits, this.range.getValue(), p -> !this.skipped.contains(keyOf(p)) && log(this.see(p)) && this.soil(side(p, class_2350.field_11033)) && (only.isEmpty() || idOf(this.see(p)).equals(only)));
            if (root != null) {
                this.kind = idOf(this.see(root)).replace("_log", "");
                this.whole(root);
                this.tries = 0;
                if (this.tree.isEmpty()) return;
                for (class_2338 p : this.tree) if (by(p) == by(root) && this.soil(side(p, class_2350.field_11033))) this.plant.add(p);
                return;
            }
            this.doing = this.scan.ready ? "Waiting for trees to grow, " + this.cut + " cut" : "Looking for trees";
            // grown again on the same spot
            if (++this.resting % 100 == 0) this.skipped.clear();
        }

        private boolean mine(class_1799 s) {
            String id = idOf(s);
            return id.endsWith("_log") || id.endsWith("_sapling") || id.equals("mangrove_propagule") || id.equals("apple") || id.equals("stick");
        }

        private void cutTree() {
            this.doing = "Cutting a " + this.kind.replace('_', ' ') + " tree, " + this.tree.size() + " logs left";
            class_2338 t = null;
            for (class_2338 p : this.tree) if (t == null || by(p) < by(t) || by(p) == by(t) && dist(mid(p), this.eye()) < dist(mid(t), this.eye())) t = p;
            // anything already in view first: no walking for a log above us
            for (class_2338 p : this.tree) if (this.sight(this.eye(), p) != null && this.sight(this.eye(), t) == null) { t = p; break; }
            class_2338 log = t;
            int r = this.mine(log);
            if (r != -1) { this.tries = 0; return; }
            // leaves between us and the log
            if (dist(this.eye(), mid(log)) < 4.6) {
                class_3965 h = this.ray(this.eye(), mid(log));
                if (h.method_17783() == class_239.class_240.field_1332 && idOf(this.see(h.method_17777())).endsWith("_leaves")) { this.mine(h.method_17777()); return; }
            }
            Walk w = this.walk(log, f -> dist(eyeAt(f), mid(log)) < 4.3, log, true, false);
            if (w == Walk.NONE || w == Walk.THERE && ++this.tries > 40) this.tree.remove(log);
            if (this.tree.isEmpty()) this.done();
        }

        private void done() {
            this.cut++;
            this.calm = 25;
        }

        private void replantTree() {
            String want = saplingOf(this.kind);
            class_2338 p = this.plant.get(0);
            if (this.tries == 0) this.done();
            if (!this.replant.getValue() || !this.has(s -> idOf(s).equals(want)) || !this.see(p).method_45474() || ++this.tries > 200) {
                this.plant.remove(0);
                if (this.plant.isEmpty()) this.tries = 0;
                return;
            }
            this.doing = "Planting";
            class_2338 soil = side(p, class_2350.field_11033);
            Walk w = this.walk("plant" + p.hashCode(), f -> !f.equals(p) && dist(eyeAt(f), mid(soil)) < 4.0 && this.sight(eyeAt(f), soil) != null, p, true, false);
            if (w == Walk.NONE) { this.plant.remove(0); return; }
            if (w != Walk.THERE || !this.hold(s -> idOf(s).equals(want))) return;
            class_243 top = new class_243(bx(p) + 0.5, by(p), bz(p) + 0.5);
            if (this.lookAt(top, 45)) {
                this.clickBlock(soil, class_2350.field_11036, class_1268.field_5808);
                this.planted.add(p);
                this.plant.remove(0);
            }
        }

        private boolean grow() {
            this.planted.removeIf(p -> !idOf(this.see(p)).endsWith("_sapling") && !idOf(this.see(p)).equals("mangrove_propagule"));
            if (this.planted.isEmpty() || !this.has(s -> is(s, class_1802.field_8324))) return false;
            this.doing = "Using bone meal";
            class_2338 p = this.planted.get(0);
            Walk w = this.walk("grow" + p.hashCode(), f -> !f.equals(p) && dist(eyeAt(f), mid(p)) < 3.8 && dist(eyeAt(f), mid(p)) > 1.8, p, false, false);
            if (w == Walk.NONE) this.planted.remove(0);
            if (w == Walk.THERE && this.hold(s -> is(s, class_1802.field_8324)) && this.lookAt(mid(p), 45) && this.now % 4 == 0) this.clickBlock(p, class_2350.field_11036, class_1268.field_5808);
            return true;
        }
    }

    // =================================================================== class_1646 Trader
    public static final class VillagerTrader extends Bot {
        private final BooleanSetting sell = flag("Sell For Emeralds", true, "Sells what you carry for emeralds");
        private final BooleanSetting buy = flag("Buy", false, "Buys the item below with your emeralds");
        private final ItemSetting item = new ItemSetting(EncryptedString.of("Item To Buy"), class_1802.field_8287);
        private final NumberSetting price = num("Highest Price", 1, 64, 10, 1, "Emeralds you want to pay at most for one trade");
        private final NumberSetting keep = num("Keep Emeralds", 0, 640, 0, 8, "Never spends below this many emeralds");
        private final NumberSetting range = num("Range", 4, 48, 16, 1, "How far away villagers may be");
        private final NumberSetting restock = num("Come Back After", 10, 600, 120, 10, "Seconds until it visits the same villager again");
        private final Map<Integer, Integer> visited = new HashMap<>();
        private class_1646 who;
        private int wait, trades, opened, asked, stuck, lastUses;

        public VillagerTrader() {
            super("Villager Trader", "Walks from villager to villager and trades for you", class_1802.field_8687, true);
            this.settings(this.sell, this.buy, this.item, this.price, this.keep, this.range, this.restock);
            SettingVisibility.set(this.item, this.buy::getValue);
            SettingVisibility.set(this.price, this.buy::getValue);
            SettingVisibility.set(this.keep, this.buy::getValue);
        }

        String testState() { return this.trades + " trades, " + this.doing; }

        void testSell() { this.sell.setValue(true); }

        @Override
        void begin() {
            this.visited.clear();
            this.who = null;
            this.trades = this.asked = this.opened = 0;
            if (!this.sell.getValue() && !this.buy.getValue()) this.quit("Switch on selling or buying first");
        }

        @Override
        boolean mayDig(class_2338 p) { return false; }

        @Override
        boolean ownScreen() { return this.me.field_7512 instanceof class_1728; }

        private boolean fits(class_1914 o) {
            if (o.method_8255()) return false;
            class_1799 a = o.method_19272(), b = o.method_8247(), out = o.method_8250();
            int emeralds = this.count(s -> is(s, class_1802.field_8687));
            if (this.sell.getValue() && is(out, class_1802.field_8687)) return this.count(s -> class_1799.method_31577(s, a)) >= amount(a) && blank(b);
            if (!this.buy.getValue() || !is(out, this.item.getItem()) || !is(a, class_1802.field_8687)) return false;
            return amount(a) <= this.price.getIntValue() && emeralds - amount(a) >= this.keep.getIntValue() && (blank(b) || this.count(s -> class_1799.method_31577(s, b)) >= amount(b));
        }

        private void leave() {
            this.visited.put(this.who == null ? -1 : this.who.method_5628(), this.now + this.restock.getIntValue() * 20);
            this.who = null;
            if (this.me.field_7512 != this.me.field_7498) this.me.method_7346();
            this.wait = 6;
            this.opened = this.asked = 0;
        }

        @Override
        void work() {
            if (this.wait > 0) { this.wait--; return; }
            if (this.me.field_7512 instanceof class_1728 menu) {
                this.doing = "Trading, " + this.trades + " trades done";
                var offers = menu.method_17438();
                // the list comes a moment after the window
                if (offers.isEmpty()) { if (++this.opened > 40) this.leave(); return; }
                if (this.packed()) { this.leave(); this.quit("Your inventory is full, " + this.trades + " trades done"); return; }
                class_1799 result = menu.field_7761.get(2).method_7677();
                if (this.asked > 0 && !blank(result)) {
                    int had = offers.get(this.asked - 1).method_8249();
                    this.click(2, 0, class_1713.field_7794);
                    this.trades += Math.max(1, offers.get(this.asked - 1).method_8249() - had);
                    this.asked = 0;
                    this.wait = 3;
                    return;
                }
                for (int i = 0; i < offers.size(); i++) if (this.fits(offers.get(i))) {
                    if (this.asked == i + 1 && ++this.stuck > 6) { this.leave(); return; }
                    if (this.asked != i + 1) this.stuck = 0;
                    menu.method_7650(i);
                    menu.method_20215(i);
                    this.me.field_3944.method_52787(new class_2863(i));
                    this.asked = i + 1;
                    this.wait = 2;
                    return;
                }
                this.leave();
                return;
            }
            if (this.who != null && (!this.who.method_5805() || this.who.method_31481())) this.who = null;
            if (this.who == null) {
                double least = this.range.getValue();
                for (class_1297 e : this.world.method_18112()) {
                    if (!(e instanceof class_1646 v) || v.method_6109() || v.method_6113() || this.visited.getOrDefault(v.method_5628(), 0) > this.now) continue;
                    if (v.method_7231().comp_3521().method_40225(class_3852.field_17051) || v.method_7231().comp_3521().method_40225(class_3852.field_17062)) continue;
                    double d = dist(spot(v), spot(this.me));
                    if (d < least) { least = d; this.who = v; }
                }
                if (this.who == null) { this.doing = "Waiting for villagers to restock, " + this.trades + " trades done"; return; }
                this.stuck = 0;
            }
            class_1646 v = this.who;
            this.doing = "Going to a villager, " + this.trades + " trades done";
            class_2338 p = at(v.method_23317(), v.method_23318() + 0.1, v.method_23321());
            boolean near = dist(this.eye(), new class_243(v.method_23317(), v.method_23318() + 1.2, v.method_23321())) < 2.9 && this.me.method_6057(v);
            if (near) {
                if (this.lookAt(new class_243(v.method_23317(), v.method_23318() + 1.4, v.method_23321()), 45)) {
                    this.mc.field_1761.method_2905(this.me, v, class_1268.field_5808);
                    this.me.method_6104(class_1268.field_5808);
                    this.wait = 12;
                    if (++this.stuck > 5) this.leave();
                }
                return;
            }
            Walk w = this.walk("v" + v.method_5628() + p.hashCode(), f -> dist(eyeAt(f), new class_243(v.method_23317(), v.method_23318() + 1.2, v.method_23321())) < 2.4, p, false, false);
            if (w == Walk.NONE || w == Walk.THERE && ++this.stuck > 60) this.leave();
        }
    }
}
