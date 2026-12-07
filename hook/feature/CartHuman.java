package hook.feature;

import java.util.Random;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_3532;
import net.minecraft.class_746;

/**
 * Human-like input for the cart modules.
 *
 * Everything goes the same way real mouse input goes: the head is turned through Entity.turn in whole mouse counts
 * (so every rotation change is a multiple of your sensitivity step, like a real mouse), never with extra rotation
 * packets - the normal movement packet of the tick carries the new rotation, exactly as in vanilla. Turns are smooth
 * per frame: they speed up fast, brake in proportion to what is left and land exactly on the target; back-to-back
 * flicks blend into each other. Delays are random (gaussian), never two things at once.
 */
final class CartHuman {
    static final Random RNG = new Random();

    private CartHuman() {
    }

    static class_310 mc() { return class_310.method_1551(); }

    /** Rotation of one mouse count with your sensitivity (vanilla MouseHandler: (s * 0.6 + 0.2)^3 * 8 * 0.15). */
    static double gcd() {
        double s = 0.5;
        try {
            Object v = mc().field_1690.method_42495().method_41753();
            if (v instanceof Double d) s = d;
        } catch (Throwable ignored) {
        }
        double f = s * 0.6 + 0.2;
        return Math.max(1.0e-4, f * f * f * 8.0 * 0.15);
    }

    static double gauss(double mean, double sd, double min, double max) {
        return Math.max(min, Math.min(max, mean + RNG.nextGaussian() * sd));
    }

    /** Random delay in ticks, at least {@code min}. */
    static int ticks(double mean, double sd, int min) {
        return (int) Math.max(min, Math.round(mean + RNG.nextGaussian() * sd));
    }

    /** Offset for an aim point on a face: mostly near the middle, never at the edge. */
    static double jitter(double amount) {
        return Math.max(-amount, Math.min(amount, RNG.nextGaussian() * amount * 0.45));
    }

    /** Turns the head by whole mouse counts (like the mouse does); returns what was really applied {yaw, pitch}. */
    static double[] turnBy(class_746 p, double dYaw, double dPitch) {
        double g = gcd();
        long cy = Math.round(dYaw / g), cp = Math.round(dPitch / g);
        if (cy == 0 && cp == 0) return new double[]{0, 0};
        float before = p.method_36455();
        p.method_5872(cy * g / 0.15, cp * g / 0.15);
        return new double[]{cy * g, p.method_36455() - before};
    }

    /** One instant flick to a rotation (whole mouse counts, lands within half a count). */
    static void turnTo(class_746 p, float yaw, float pitch) {
        turnBy(p, class_3532.method_15393(yaw - p.method_36454()), pitch - p.method_36455());
    }

    static void turnTo(class_746 p, float[] rot) { turnTo(p, rot[0], rot[1]); }

    static double angle(class_746 p, float yaw, float pitch) {
        double dy = class_3532.method_15393(yaw - p.method_36454()), dp = pitch - p.method_36455();
        return Math.sqrt(dy * dy + dp * dp);
    }

    /**
     * Clean, fast head movement toward a rotation. The turn speed is a 2D velocity that is steered toward the target:
     * it builds up quickly, slows down in proportion to what is left and lands exactly on the target (within half a
     * mouse count). When a new target comes while still moving, the velocity carries over, so one flick bends smoothly
     * into the next instead of stopping and starting again.
     */
    static final class Turner {
        private boolean active;
        private float tYaw, tPitch;
        private double vy, vp, maxSpeed, decel, accel, startDist;
        private double resYaw, resPitch;
        private long lastNs;
        long lastFrameNs;
        // give up as soon as you move the mouse yourself (used for the look back after a bow cart)
        private boolean yieldToMouse, userMoved;
        private float expYaw, expPitch;
        private boolean hasExp;

        boolean active() { return this.active; }

        /** True once the turn was cancelled because you moved the mouse yourself. */
        boolean userMoved() { return this.userMoved; }

        void stop() {
            this.active = false;
            this.vy = this.vp = 0;
            this.resYaw = this.resPitch = 0;
            this.hasExp = false;
        }

        /** @param speed top speed in degrees per tick (110 = a fast flick) */
        void aim(class_746 p, float yaw, float pitch, double speed, boolean yieldToMouse) {
            boolean fresh = !this.active;
            this.active = true;
            this.userMoved = false;
            this.yieldToMouse = yieldToMouse;
            this.tYaw = yaw;
            this.tPitch = class_3532.method_15363(pitch, -90.0f, 90.0f);
            double k = Math.max(0.4, speed / 110.0);
            this.maxSpeed = speed * 20.0;
            this.decel = 22000.0 * k;          // deg/s^2: soft, even braking (a bell-shaped speed curve, no hard stop)
            this.accel = 26.0 * Math.sqrt(k);  // 1/s: smooth build-up of speed (lower = softer start)
            this.startDist = angle(p, this.tYaw, this.tPitch);
            if (fresh) {
                this.vy = this.vp = 0;
                this.resYaw = this.resPitch = 0;
                this.lastNs = 0;
                this.hasExp = false;
            }
        }

        /** Let the current motion glide out on its own; your mouse takes over the moment you move it. */
        void release() {
            this.yieldToMouse = true;
        }

        /** Moves the target (e.g. the player walked a bit) without restarting the motion. */
        void retarget(float yaw, float pitch) {
            this.tYaw = yaw;
            this.tPitch = class_3532.method_15363(pitch, -90.0f, 90.0f);
        }

        /** Angle left to the target. */
        double dist(class_746 p) {
            return this.active ? angle(p, this.tYaw, this.tPitch) : 0.0;
        }

        /** Called every rendered frame (and from the tick when no frame was drawn). */
        void frame(class_746 p) {
            long now = System.nanoTime();
            this.lastFrameNs = now;
            if (!this.active || p == null) return;
            if (this.yieldToMouse && this.hasExp
                    && (Math.abs(class_3532.method_15393(p.method_36454() - this.expYaw)) > 0.05 || Math.abs(p.method_36455() - this.expPitch) > 0.05)) {
                this.userMoved = true; // your own mouse wins
                this.stop();
                return;
            }
            double dt = this.lastNs == 0 ? 1.0 / 60.0 : (now - this.lastNs) / 1.0e9;
            this.lastNs = now;
            dt = Math.max(0.001, Math.min(0.1, dt)); // low FPS: bigger steps, same speed
            double ey = class_3532.method_15393(this.tYaw - p.method_36454()) - this.resYaw;
            double ep = this.tPitch - p.method_36455() - this.resPitch;
            double g = gcd();
            double d = Math.sqrt(ey * ey + ep * ep);
            if (d < g * 0.5) {
                this.vy = this.vp = 0;
                this.remember(p);
                return;
            }
            // small sub steps keep the motion the same at any FPS
            int n = (int) Math.ceil(dt / 0.004);
            double h = dt / n, my = 0, mp = 0;
            for (int i = 0; i < n; i++) {
                double ry = ey - my, rp = ep - mp, rd = Math.sqrt(ry * ry + rp * rp);
                if (rd < 1.0e-4) { this.vy = this.vp = 0; break; }
                // brake evenly so it glides in: the speed that still stops exactly on the target
                // ...and in the last degrees ease out softly (speed fades with the distance left), so the motion
                // settles into the target instead of stopping dead
                double want = Math.min(this.maxSpeed, Math.min(Math.sqrt(2.0 * this.decel * rd), rd * 16.0 + 1.5));
                double ux = ry / rd, up = rp / rd;
                // a soft wrist-like bend: sideways flicks dip slightly, fading out before the landing
                double bend = 0.14 * Math.min(1.0, rd / Math.max(4.0, this.startDist)) * Math.min(1.0, rd / 3.0);
                double wy = (ux + up * bend) * want, wp = (up - ux * bend) * want;
                double a = Math.min(1.0, h * this.accel);
                this.vy += (wy - this.vy) * a;
                this.vp += (wp - this.vp) * a;
                double sy = this.vy * h, sp = this.vp * h;
                double s = Math.sqrt(sy * sy + sp * sp);
                if (s >= rd) { my += ry; mp += rp; break; } // lands exactly, never past the target
                my += sy;
                mp += sp;
            }
            this.resYaw += my;
            this.resPitch += mp;
            double[] done = turnBy(p, this.resYaw, this.resPitch);
            this.resYaw -= done[0];
            this.resPitch -= done[1];
            if (Math.abs(this.resPitch) > 5) this.resPitch = 0; // clamped at straight up / down
            this.remember(p);
        }

        private void remember(class_746 p) {
            this.expYaw = p.method_36454();
            this.expPitch = p.method_36455();
            this.hasExp = true;
        }

        /** Tick fallback: if no frame was drawn for a while (minimised...), move one tick's worth. */
        void tickFallback(class_746 p) {
            if (System.nanoTime() - this.lastFrameNs > 120_000_000L) {
                this.lastNs = System.nanoTime() - 50_000_000L;
                this.frame(p);
            }
        }
    }

    /** Where your view line meets a block face, kept {@code inset} away from its edges: the least head movement. */
    static class_243 nearestOnFace(class_243 eye, class_243 dir, net.minecraft.class_2338 pos, net.minecraft.class_2350 face, double inset) {
        double[] lo = {pos.method_10263(), pos.method_10264(), pos.method_10260()};
        double[] e = {eye.field_1352, eye.field_1351, eye.field_1350}, d = {dir.field_1352, dir.field_1351, dir.field_1350};
        int axis = face.method_10166().ordinal(); // X=0, Y=1, Z=2
        double plane = lo[axis] + (face.method_10171() == net.minecraft.class_2350.class_2352.field_11056 ? 1.0 : 0.0);
        double[] c = {lo[0] + 0.5, lo[1] + 0.5, lo[2] + 0.5};
        c[axis] = plane;
        double t = Math.abs(d[axis]) > 1.0e-4 ? (plane - e[axis]) / d[axis] : -1;
        if (t <= 0) t = Math.sqrt(sq(c[0] - e[0]) + sq(c[1] - e[1]) + sq(c[2] - e[2]));
        double[] r = new double[3];
        for (int i = 0; i < 3; i++) r[i] = i == axis ? plane : Math.max(lo[i] + inset, Math.min(lo[i] + 1 - inset, e[i] + d[i] * t));
        return new class_243(r[0], r[1], r[2]);
    }

    /** Where your view line meets height y inside the block column of r (rail top), kept inside by {@code inset}. */
    static class_243 nearestOnTop(class_243 eye, class_243 dir, net.minecraft.class_2338 r, double y, double inset) {
        double t = dir.field_1351 < -1.0e-4 ? (y - eye.field_1351) / dir.field_1351 : eye.method_1022(class_243.method_24953(r));
        double x = Math.max(r.method_10263() + inset, Math.min(r.method_10263() + 1 - inset, eye.field_1352 + dir.field_1352 * t));
        double z = Math.max(r.method_10260() + inset, Math.min(r.method_10260() + 1 - inset, eye.field_1350 + dir.field_1350 * t));
        return new class_243(x, y, z);
    }

    private static double sq(double v) { return v * v; }

    /** Point on a block face, nudged randomly away from the middle (never near the edge). */
    static class_243 facePoint(net.minecraft.class_2338 pos, net.minecraft.class_2350 face, double amount) {
        double x = pos.method_10263() + 0.5 + face.method_10148() * 0.5;
        double y = pos.method_10264() + 0.5 + face.method_10164() * 0.5;
        double z = pos.method_10260() + 0.5 + face.method_10165() * 0.5;
        if (face.method_10148() == 0) x += jitter(amount);
        if (face.method_10164() == 0) y += jitter(amount);
        if (face.method_10165() == 0) z += jitter(amount);
        return new class_243(x, y, z);
    }
}
