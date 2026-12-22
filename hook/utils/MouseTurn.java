package hook.utils;

import net.minecraft.class_310;
import net.minecraft.class_3532;
import net.minecraft.class_746;

/** Turns of the view in whole mouse steps, with your sensitivity, the same way the game turns the view for a real mouse. */
public final class MouseTurn {
    private static final boolean WATCH = Boolean.getBoolean("hook.mouse");
    /** The view the server knows. */
    private static float seenYaw, seenPitch;
    private static int good, bad;

    /** What is left of turns that were smaller than one step. */
    public static final class Rest {
        private double yaw, pitch;

        public void clear() {
            this.yaw = this.pitch = 0.0;
        }
    }

    /**
     * The speed of a hand on the mouse: it builds up quickly, slows down with what is left of the way and lands softly.
     * A wide flick is faster than a small correction, sideways ones bend a little and no two are the same.
     */
    public static final class Hand {
        private final java.util.Random random = new java.util.Random();
        private double vy, vp, most, brake, build, bend, way;

        /** @param speed top speed in degrees per tick (110 = a fast flick), @param way degrees to go */
        public void start(double speed, double way) {
            speed *= this.vary(1.0, 0.07, 0.84, 1.16);
            this.bend = this.vary(0.12, 0.04, 0.03, 0.2) * (this.random.nextInt(5) == 0 ? -1 : 1);
            double k = Math.max(0.4, speed / 110.0);
            this.most = speed * 20.0;
            this.brake = 22000.0 * k;
            this.build = 26.0 * Math.sqrt(k) * this.vary(1.0, 0.08, 0.82, 1.18);
            this.way = way;
        }

        public void stop() {
            this.vy = this.vp = 0.0;
        }

        private double vary(double mean, double by, double min, double max) {
            return Math.max(min, Math.min(max, mean + this.random.nextGaussian() * by));
        }

        /** The turn {yaw, pitch} of the next {@code dt} seconds when this much is left. */
        public double[] move(double yaw, double pitch, double dt) {
            // small steps in between keep the motion the same at any FPS
            int n = (int) Math.ceil(dt / 0.004);
            double h = dt / n, my = 0, mp = 0;
            for (int i = 0; i < n; i++) {
                double ry = yaw - my, rp = pitch - mp, left = Math.sqrt(ry * ry + rp * rp);
                if (left < 1.0e-4) {
                    this.stop();
                    break;
                }
                // the speed that still stops on the target; the last degrees ease out softly instead of stopping dead
                double want = Math.min(this.most, Math.min(Math.sqrt(2.0 * this.brake * left), left * 16.0 + 1.5));
                double ux = ry / left, up = rp / left;
                double b = this.bend * Math.min(1.0, left / Math.max(4.0, this.way)) * Math.min(1.0, left / 3.0);
                double a = Math.min(1.0, h * this.build);
                this.vy += ((ux + up * b) * want - this.vy) * a;
                this.vp += ((up - ux * b) * want - this.vp) * a;
                double sy = this.vy * h, sp = this.vp * h;
                if (Math.sqrt(sy * sy + sp * sp) >= left) {
                    my += ry;
                    mp += rp;
                    break; // lands on it, never past it
                }
                my += sy;
                mp += sp;
            }
            return new double[]{my, mp};
        }
    }

    private MouseTurn() {
    }

    /** One mouse step before the game's own factor of 0.15. Looking through a spyglass makes it eight times finer. */
    private static double raw() {
        class_310 mc = class_310.method_1551();
        double f = mc.field_1690.method_42495().method_41753() * 0.6 + 0.2, g = f * f * f;
        return mc.field_1690.method_31044().method_31034() && mc.field_1724 != null && mc.field_1724.method_31550() ? g : g * 8.0;
    }

    /** One mouse step in degrees. */
    public static double step() {
        return Math.max(1.0e-4, raw() * 0.15);
    }

    /** Turns by about this many degrees, in whole steps, and says how far. The part that is left over goes into the next turn. */
    public static double[] by(class_746 p, double yaw, double pitch, Rest rest) {
        double g = step();
        if (rest != null) {
            yaw += rest.yaw;
            pitch += rest.pitch;
        }
        long x = Math.round(yaw / g), y = Math.round(pitch / g);
        if (rest != null) {
            rest.yaw = yaw - x * g;
            rest.pitch = pitch - y * g;
        }
        if (x == 0 && y == 0) return new double[]{0.0, 0.0};
        float before = p.method_36455();
        p.method_5872(x * raw(), y * raw());
        return new double[]{x * g, p.method_36455() - before};
    }

    /** Turns to the view that is closest to this one and that a mouse can reach. */
    public static void to(class_746 p, float yaw, float pitch) {
        by(p, class_3532.method_15393(yaw - p.method_36454()), pitch - p.method_36455(), null);
    }

    /** The view closest to this one that a mouse can reach from where you look now. */
    public static float[] near(class_746 p, float yaw, float pitch) {
        return near(p, yaw, pitch, 0, 0);
    }

    /** The same, a few steps further to the side and down. */
    public static float[] near(class_746 p, float yaw, float pitch, int right, int down) {
        double g = step();
        long x = Math.round(class_3532.method_15393(yaw - p.method_36454()) / g) + right, y = Math.round((pitch - p.method_36455()) / g) + down;
        return new float[]{p.method_36454() + (float) (x * raw()) * 0.15f, class_3532.method_15363(p.method_36455() + (float) (y * raw()) * 0.15f, -90.0f, 90.0f)};
    }

    /** The view a mouse can reach from this one that is closest to the wanted one. */
    public static float[] from(float yaw, float pitch, double right, double down) {
        double g = step();
        return new float[]{yaw + (float) (Math.round(right / g) * raw()) * 0.15f, class_3532.method_15363(pitch + (float) (Math.round(down / g) * raw()) * 0.15f, -90.0f, 90.0f)};
    }

    /** Straight down, as far as whole steps go. */
    public static float down(class_746 p) {
        double g = step();
        return Math.min(90.0f, p.method_36455() + (float) (Math.floor((90.0 - p.method_36455()) / g) * raw()) * 0.15f);
    }

    /** Bots turn the view themselves: moves it onto the closest whole step from what the server knows. */
    public static void settle(class_746 p) {
        double g = step(), y = class_3532.method_15393(p.method_36454() - seenYaw) / g, x = (p.method_36455() - seenPitch) / g;
        double offY = Math.round(y) - y, offX = Math.round(x) - x;
        if (Math.abs(offY) > 0.01) p.method_36456(p.method_36454() + (float) (offY * g));
        if (Math.abs(offX) > 0.01 && Math.abs(p.method_36455()) < 90.0f) p.method_36457(class_3532.method_15363(p.method_36455() + (float) (offX * g), -90.0f, 90.0f));
    }

    /** The movement of this tick went out with this view. */
    public static void sent(class_746 p) {
        if (WATCH) watch(p);
        seenYaw = p.method_36454();
        seenPitch = p.method_36455();
    }

    /** Test: does every view the server gets lie on a mouse step from the last one, and how fast was the turn? */
    private static void watch(class_746 p) {
        double g = step(), y = class_3532.method_15393(p.method_36454() - seenYaw) / g, x = (p.method_36455() - seenPitch) / g;
        boolean edge = Math.abs(p.method_36455()) >= 90.0f || Math.abs(seenPitch) >= 90.0f;
        if (Math.abs(y) > 1.0e-3 || Math.abs(x) > 1.0e-3) {
            boolean ok = Math.abs(y - Math.round(y)) < 0.02 && (edge || Math.abs(x - Math.round(x)) < 0.02);
            if (ok) good++;
            else bad++;
            System.out.println("CARTTEST MOUSE " + (ok ? "ok" : "OFF") + " " + String.format(java.util.Locale.ROOT, "%.3f %.3f", y, x) + " speed " + Math.round(Math.hypot(y, x) * g * 20.0) + " good " + good + " off " + bad);
        }
    }
}
