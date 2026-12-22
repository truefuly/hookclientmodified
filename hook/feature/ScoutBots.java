package hook.feature;

import hook.manager.Friends;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ButtonSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.StringSetting;
import hook.utils.EncryptedString;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_9334;
import net.minecraft.class_2561;
import net.minecraft.class_3417;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1533;
import net.minecraft.class_1657;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1937;
import net.minecraft.class_2902;
import net.minecraft.class_3965;
import net.minecraft.class_239;
import net.minecraft.class_243;

/** The bots that look around for you: Elytra Pilot, Elytra Finder, Base Alert, Anchor Hunter. */
public final class ScoutBots {
    private ScoutBots() {
    }

    /** Shared by the two that fly: take off, hold a height, go round what is in the way, land. */
    abstract static class Flyer extends Bot {
        final NumberSetting height = num("Fly Height", 60, 400, 180, 5, "The height it flies at");
        final BooleanSetting swapWorn = flag("Change Worn Elytra", true, "Puts on another elytra before the one you wear breaks");
        private int boost, jumpWait, starting, dodge;
        private float dodgeYaw;
        boolean landing;

        Flyer(String name, String text, net.minecraft.class_1792 tile) {
            super(name, text, tile, true);
        }

        @Override
        boolean eats() { return true; }

        void ready() {
            this.boost = this.starting = this.dodge = 0;
            this.landing = false;
        }

        static boolean rocket(class_1799 s) {
            if (!is(s, class_1802.field_8639)) return false;
            var f = s.method_58694(class_9334.field_49616);
            return f == null || f.comp_2392().isEmpty(); // the ones with a star hurt
        }

        private static boolean wings(class_1799 s) { return is(s, class_1802.field_8833) && lifeLeft(s) > 12; }

        /** An elytra that still lasts on the back. False when there is none. */
        boolean dressed() {
            class_1799 worn = this.me.method_6118(class_1304.field_6174);
            if (wings(worn)) return true;
            if (is(worn, class_1802.field_8833) && !this.swapWorn.getValue() && lifeLeft(worn) > 1) return true;
            if (this.me.field_7512 != this.me.field_7498) return true;
            for (int i = 0; i < 36; i++) if (wings(this.me.method_31548().method_5438(i))) {
                int slot = i < 9 ? i + 36 : i;
                this.click(slot, 0, class_1713.field_7790);
                this.click(6, 0, class_1713.field_7790);
                this.click(slot, 0, class_1713.field_7790);
                return true;
            }
            return is(worn, class_1802.field_8833) && lifeLeft(worn) > 1 && this.me.method_6128();
        }

        /** Air under us. */
        double above() {
            class_3965 h = this.ray(spot(this.me), new class_243(this.me.method_23317(), this.me.method_23318() - 200, this.me.method_23321()));
            return h.method_17783() == class_239.class_240.field_1332 ? this.me.method_23318() - h.method_17784().field_1351 : 200;
        }

        private boolean blocked(float yaw, float pitch, double far) {
            double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
            class_243 e = this.eye(), dir = new class_243(-Math.sin(a) * Math.cos(b), -Math.sin(b), Math.cos(a) * Math.cos(b));
            for (int s = -1; s <= 1; s++) {
                class_243 from = new class_243(e.field_1352 + Math.cos(a) * s * 0.8, e.field_1351, e.field_1350 + Math.sin(a) * s * 0.8);
                if (this.ray(from, new class_243(from.field_1352 + dir.field_1352 * far, from.field_1351 + dir.field_1351 * far, from.field_1350 + dir.field_1350 * far)).method_17783() == class_239.class_240.field_1332) return true;
            }
            return false;
        }

        /** One tick of flying to a place. True when it stands on the ground there. */
        boolean flyTo(double x, double z, boolean land) {
            double dx = x - this.me.method_23317(), dz = z - this.me.method_23321(), away = Math.hypot(dx, dz), y = this.me.method_23318(), high = this.height.getValue();
            float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
            if (!this.me.method_6128()) {
                if (land && this.ground() && away < 40) return true;
                if (!this.dressed()) { this.quit("No elytra that still lasts"); return false; }
                if (!this.has(Flyer::rocket)) { this.quit("No firework rockets (without a star) left"); return false; }
                if (this.landing && this.ground()) this.landing = false;
                this.doing = "Taking off";
                if (++this.starting > 200) { this.quit("Can't take off here, go somewhere with open sky"); return false; }
                this.turn(yaw, -35, 30);
                // a jump, then jump again in the air opens the wings
                this.jump = this.ground() || this.me.method_18798().field_1351 < 0.05 && this.now % 2 == 0;
                this.boost = 0;
                return false;
            }
            this.starting = 0;
            class_243 v = this.me.method_18798();
            double speed = Math.sqrt(v.field_1352 * v.field_1352 + v.field_1351 * v.field_1351 + v.field_1350 * v.field_1350), air = this.above();
            if (this.boost > 0) this.boost--;
            if (land && (this.landing || away < Math.max(30, air * 1.3 + 10))) {
                this.landing = true;
                this.doing = "Landing";
                float pitch;
                if (air < 7) pitch = v.field_1351 < -0.35 ? -30 : -8;
                else if (away > air * 1.1) pitch = (float) Math.min(45, Math.toDegrees(Math.atan2(air - 5, Math.max(away - 6, 1))));
                else {
                    // too high for the straight way down: circles
                    yaw += away < 25 ? 80 : 45;
                    pitch = air > 60 ? 46 : 32;
                }
                if (air >= 7 && this.blocked(yaw, pitch, 14)) pitch = -25;
                this.turn(yaw, pitch, 18);
                return false;
            }
            if (this.dodge > 0) this.dodge--;
            double off = high - y;
            float pitch = (float) Math.max(-40, Math.min(30, -off * 1.4));
            if (off > 0 && speed < 0.7 && this.boost == 0) pitch = Math.min(pitch, -15);
            if (this.dodge == 0 && this.blocked(yaw, pitch, 45)) {
                // a mountain or a tower: over it, or the side that is free
                this.dodge = 25;
                this.dodgeYaw = yaw;
                if (this.blocked(yaw, -45, 40)) for (int a = 30; a <= 150; a += 30) {
                    if (!this.blocked(yaw + a, -20, 45)) { this.dodgeYaw = yaw + a; break; }
                    if (!this.blocked(yaw - a, -20, 45)) { this.dodgeYaw = yaw - a; break; }
                }
            }
            if (this.dodge > 0) { yaw = this.dodgeYaw; pitch = -40; }
            this.turn(yaw, pitch, 18);
            boolean slow = speed < 1.05 && off > -6 || this.dodge > 0 && speed < 1.2;
            if (slow && this.boost == 0 && this.me.method_36455() < 15) {
                if (!this.hold(Flyer::rocket)) {
                    if (!this.has(Flyer::rocket)) {
                        this.say("Out of rockets, landing");
                        this.outOfFuel();
                    }
                    return false;
                }
                this.useHeld();
                this.boost = 24;
            }
            this.dressed();
            return false;
        }

        void outOfFuel() { this.quit("No rockets left, glide down by hand"); }
    }

    // =================================================================== Elytra Pilot
    public static final class ElytraPilot extends Flyer {
        private final StringSetting toX = new StringSetting(EncryptedString.of("Target X"), "0").setDescription(EncryptedString.of("Where to fly, the X from your F3 screen"));
        private final StringSetting toZ = new StringSetting(EncryptedString.of("Target Z"), "0").setDescription(EncryptedString.of("Where to fly, the Z from your F3 screen"));
        private final BooleanSetting land = flag("Land There", true, "Lands at the target. Off: the bot switches itself off above it");
        private double x, z, all;
        private boolean empty;

        public ElytraPilot() {
            super("Elytra Pilot", "Flies to coordinates with your elytra and lands", class_1802.field_8833);
            this.settings(this.toX, this.toZ, this.height, this.land, this.swapWorn);
        }

        /** Self-test. */
        void testTarget(int x, int z) { this.toX.setValue("" + x); this.toZ.setValue("" + z); }

        @Override
        void begin() {
            this.ready();
            this.empty = false;
            try {
                this.x = Double.parseDouble(this.toX.getValue().trim().replace(',', '.')) + 0.5;
                this.z = Double.parseDouble(this.toZ.getValue().trim().replace(',', '.')) + 0.5;
            } catch (NumberFormatException e) {
                this.quit("Target X and Target Z must be numbers");
                return;
            }
            this.all = Math.hypot(this.x - this.me.method_23317(), this.z - this.me.method_23321());
            if (this.all < 30) this.quit("You are already there");
        }

        @Override
        void outOfFuel() {
            // down where we are
            this.empty = true;
            this.x = this.me.method_23317();
            this.z = this.me.method_23321();
        }

        @Override
        void work() {
            double away = Math.hypot(this.x - this.me.method_23317(), this.z - this.me.method_23321());
            this.doing = Math.round(away) + " blocks to go";
            if (!this.land.getValue() && !this.empty && away < 20) { this.quit("Arrived, you have the controls"); return; }
            if (this.flyTo(this.x, this.z, this.land.getValue() || this.empty)) this.quit(this.empty ? "Landed, no rockets left" : "Landed " + Math.round(away) + " blocks from the target");
        }
    }

    // =================================================================== Elytra Finder
    public static final class ElytraFinder extends Flyer {
        private final BooleanSetting fly = flag("Fly Around", false, "Flies on in the direction you look and searches there. Off: only marks what is around you");
        private final BooleanSetting go = flag("Land At The Ship", true, "Flies to the ship it found and lands there");
        private final BooleanSetting sound = flag("Sound", true, "Plays a sound when it finds one");
        private final Map<Long, class_2338> found = new LinkedHashMap<>();
        private Scan heads;
        private float course;
        private class_2338 ship;
        private double sx, sz;

        public ElytraFinder() {
            super("Elytra Finder", "Searches the End for ships with an elytra", class_1802.field_8712);
            this.settings(this.fly, this.go, this.height, this.sound, this.swapWorn);
            this.height.getValue(120.0);
        }

        int testFound() { return this.found.size(); }

        @Override
        void begin() {
            this.ready();
            this.found.clear();
            this.ship = null;
            this.course = this.me.method_36454();
            this.sx = this.me.method_23317();
            this.sz = this.me.method_23321();
            this.heads = new Scan(s -> idOf(s).equals("dragon_wall_head"));
            if (this.world.method_27983() != class_1937.field_25181) this.quit("Ships are only in the End");
        }

        private void add(class_2338 p, boolean sure) {
            for (class_2338 o : this.found.values()) if (Math.hypot(bx(o) - bx(p), bz(o) - bz(p)) < 48) return;
            this.found.put(keyOf(p), p);
            this.say((sure ? "Elytra" : "End ship") + " at " + xyz(p));
            if (this.sound.getValue()) this.me.method_5783(class_3417.field_14709, 1.0f, 1.0f);
            if (this.ship == null && this.go.getValue() && this.fly.getValue()) this.ship = p;
        }

        @Override
        void work() {
            for (class_1297 e : this.world.method_18112()) if (e instanceof class_1533 f && is(f.method_6940(), class_1802.field_8833)) this.add(at(f.method_23317(), f.method_23318(), f.method_23321()), true);
            this.heads.look(160, 60);
            // the head hangs at the bow of every ship, seen from much further away than the elytra
            for (class_2338 p : this.heads.hits) this.add(p, false);
            this.doing = this.found.isEmpty() ? "Searching" : this.found.size() + (this.found.size() == 1 ? " ship found" : " ships found");
            if (!this.fly.getValue()) return;
            if (this.ship != null) {
                if (this.flyTo(bx(this.ship) + 0.5, bz(this.ship) + 0.5, true)) this.quit("Landed next to the ship at " + xyz(this.ship));
                return;
            }
            // straight on, always a point far ahead
            double a = Math.toRadians(this.course), far = Math.hypot(this.me.method_23317() - this.sx, this.me.method_23321() - this.sz) + 400;
            String was = this.doing;
            this.flyTo(this.sx - Math.sin(a) * far, this.sz + Math.cos(a) * far, false);
            if (this.me.method_6128()) this.doing = was + ", " + Math.round(far - 400) + " blocks flown";
        }

        @Override
        boolean paints() { return !this.found.isEmpty(); }

        @Override
        void paint(BaseFinder.Draw d) {
            Color c = new Color(UiPalette.accent(1.0f));
            for (class_2338 p : this.found.values()) {
                d.block(p, c, 90);
                d.box(bx(p) + 0.3, by(p), bz(p) + 0.3, bx(p) + 0.7, 320, bz(p) + 0.7, c, 60);
            }
        }
    }

    // =================================================================== Base Alert
    public static final class BaseAlert extends Bot {
        public enum Way { Chat, Sound, Both }

        private final NumberSetting range = num("Range", 8, 256, 96, 8, "How close a player may come. You only see players your server shows you");
        private final ModeSetting<Way> way = new ModeSetting<>(EncryptedString.of("Alert With"), Way.Both, Way.class).setDescription(EncryptedString.of("A message, a sound or both"));
        private final BooleanSetting friends = Friends.setting(true, "No alert for players on your friends list");
        private final BooleanSetting leave = flag("Leave The Server", false, "Disconnects you right away when somebody comes");
        private final NumberSetting again = num("Repeat After", 5, 600, 60, 5, "Seconds until the same player is reported again");
        private final Map<String, Integer> told = new HashMap<>();
        private int alerts;

        public BaseAlert() {
            super("Base Alert", "Warns you as soon as a player comes close", class_1802.field_16315, false);
            this.settings(this.range, this.way, this.friends, this.leave, this.again);
        }

        int testAlerts() { return this.alerts; }

        @Override
        boolean eats() { return false; }

        @Override
        void begin() {
            this.told.clear();
            this.alerts = 0;
        }

        @Override
        void work() {
            if (this.now % 5 != 0) return;
            for (class_1297 e : List.copyOf(collectAll(this.world.method_18112()))) {
                if (!(e instanceof class_1657 o) || o == this.me || o.method_7325() || Friends.skip(this.friends, o)) continue;
                double d = dist(spot(o), spot(this.me));
                String name = o.method_5820();
                if (d > this.range.getValue() || this.told.getOrDefault(name, -99999) + this.again.getIntValue() * 20 > this.now && this.told.containsKey(name)) continue;
                this.told.put(name, this.now);
                this.alerts++;
                if (!this.way.isMode(Way.Sound)) this.say(name + " is " + Math.round(d) + " blocks away at " + xyz(at(o.method_23317(), o.method_23318(), o.method_23321())));
                if (!this.way.isMode(Way.Chat)) this.me.method_5783(class_3417.field_14709, 1.0f, 0.6f);
                if (this.leave.getValue()) {
                    this.toggle();
                    this.me.field_3944.method_48296().method_10747(class_2561.method_43470("Base Alert: " + name + " came within " + Math.round(d) + " blocks"));
                    return;
                }
            }
        }

        private static List<class_1297> collectAll(Iterable<class_1297> all) {
            List<class_1297> out = new ArrayList<>();
            for (class_1297 e : all) out.add(e);
            return out;
        }
    }

    // =================================================================== Anchor Hunter
    public static final class AnchorHunter extends Bot {
        private final NumberSetting range = num("Range", 16, 192, 96, 16, "How far around you it searches");
        private final BooleanSetting beds = flag("Beds", true, "Also beds, where players respawn in the overworld");
        private final BooleanSetting charged = flag("Only Charged Anchors", false, "Skips anchors nobody can respawn at");
        private final BooleanSetting lines = flag("Tracers", true, "Lines from your crosshair to every find");
        private final BooleanSetting tell = flag("Chat Alerts", true, "Writes the coordinates of every new find in the chat");
        private final Set<Long> told = new HashSet<>();
        private Scan scan;
        private List<class_2338> show = List.of();

        public AnchorHunter() {
            super("Anchor Hunter", "Finds respawn anchors and beds, the places players come back to", class_1802.field_23141, false);
            ButtonSetting list = new ButtonSetting(EncryptedString.of("Copy List"), () -> {
                StringBuilder b = new StringBuilder();
                for (class_2338 p : this.show) b.append(xyz(p)).append('\n');
                this.mc.field_1774.method_1455(b.toString());
                this.say(this.show.size() + " places copied");
            });
            list.setDescription(EncryptedString.of("Copies the coordinates of everything it marks right now"));
            this.settings(this.range, this.beds, this.charged, this.lines, this.tell, list);
        }

        int testFound() { return this.show.size(); }

        @Override
        boolean eats() { return false; }

        @Override
        void begin() {
            this.told.clear();
            this.show = List.of();
            this.scan = new Scan(s -> {
                String id = idOf(s);
                if (id.equals("respawn_anchor")) return !this.charged.getValue() || s.method_11656().entrySet().stream().anyMatch(e -> e.getKey().method_11899().equals("charges") && !"0".equals(String.valueOf(e.getValue())));
                // one half is enough
                return this.beds.getValue() && id.endsWith("_bed") && s.method_11656().entrySet().stream().anyMatch(e -> e.getKey().method_11899().equals("part") && String.valueOf(e.getValue()).equalsIgnoreCase("head"));
            });
        }

        @Override
        void work() {
            this.scan.look(this.range.getIntValue(), 40);
            if (this.now % 10 != 0) return;
            List<class_2338> out = new ArrayList<>();
            for (class_2338 p : this.scan.hits) {
                if (dist(mid(p), spot(this.me)) > this.range.getValue() || !this.scan.want.test(this.see(p))) continue;
                out.add(p);
                if (this.told.add(keyOf(p)) && this.tell.getValue()) this.say((idOf(this.see(p)).endsWith("_bed") ? "Bed" : "Respawn anchor") + " at " + xyz(p));
            }
            this.show = out;
        }

        @Override
        boolean paints() { return !this.show.isEmpty(); }

        @Override
        void paint(BaseFinder.Draw d) {
            Color anchor = new Color(0xB45CFF), bed = new Color(0xFF5C6C);
            for (class_2338 p : this.show) {
                Color c = idOf(this.see(p)).endsWith("_bed") ? bed : anchor;
                d.block(p, c, 70);
                if (this.lines.getValue()) d.tracer(mid(p), c);
            }
        }
    }
}
