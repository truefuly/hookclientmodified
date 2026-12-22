package hook.killfx;

import net.minecraft.class_4587;
import org.joml.Quaternionf;

/** How the real body of a mob goes. out = when its things appear, end = when nothing of the body is left (seconds). */
enum MobBody {
    /** The dragon falls apart in its own way, until the big burst. */
    DRAGON(2.2f, 2.25f),
    /** Falls over on its side. */
    TIP(0.3f, 0.95f),
    /** Falls straight into its parts. */
    CRUMBLE(0.12f, 0.24f),
    /** Goes flat like jelly. */
    SQUASH(0.2f, 0.75f),
    /** A small swell and it is gone. */
    POP(0.18f, 0.2f),
    /** Swells up more and more, then bursts. */
    SWELL(0.6f, 0.62f),
    /** Turns faster and faster and goes up. */
    SPIN(0.55f, 0.85f),
    /** Goes down into the ground. */
    SINK(0.1f, 0.95f),
    /** Drifts up and gets small. */
    FLOAT(0.3f, 1.1f),
    /** Pulled together into a thin line. */
    IMPLODE(0.4f, 0.45f),
    /** Jumps and lands on its back. */
    FLIP(0.35f, 1f),
    /** One last jump with a somersault. */
    HOP(0.5f, 0.6f),
    /** Jumps head first into the ground. */
    DIVE(0.45f, 0.65f),
    /** Rolls away. */
    ROLL(0.5f, 0.8f),
    /** Straight up and away. */
    FLY(0.15f, 0.9f),
    /** Falls on its nose. */
    KNEEL(0.35f, 0.95f),
    /** Trembles, then it is gone. */
    SHAKE(0.45f, 0.5f),
    /** Goes up on its hind legs. */
    REAR(0.45f, 0.95f),
    /** Stands still like ice, then breaks. */
    FREEZE(0.45f, 0.47f),
    /** Just gets small. */
    SHRINK(0.15f, 0.4f),
    /** Slides away and gets thin. */
    FADE(0.3f, 0.8f),
    /** Runs forward and hits the ground. */
    CHARGE(0.35f, 0.9f),
    /** Melts slowly into a puddle. */
    MELT(0.5f, 1.1f),
    /** Its own axe hits it: leans, then falls back. */
    CHOP(0.15f, 0.9f),
    /** Three heartbeats, then back into the ground. */
    WARDEN(1.3f, 2.1f),
    /** Shakes harder and harder until it bursts. */
    WITHER(1.2f, 1.22f);

    final float out, end;

    MobBody(float out, float end) {
        this.out = out;
        this.end = end;
    }

    /** 1 right on a heartbeat, 0 between them. */
    static float beat(float t) {
        float k = (t + 10f * 0.42f - 0.05f) % 0.42f;
        return (float) Math.exp(-k * 9f);
    }

    private static float s(float t, float a, float b) { return Scene.smooth(Scene.seg(t, a, b)); }

    /** Falls to 1 and bounces a little. */
    private static float land(float k) {
        if (k >= 1f) return 1f;
        return k < 0.7f ? k * k / 0.49f : 1f - 0.12f * (float) Math.sin((k - 0.7f) / 0.3f * Math.PI);
    }

    /** Moves the body, feet at 0 and yaw the way it looks; false once it is gone. */
    boolean pose(class_4587 m, float yaw, float t, float w, float h) {
        if (this == DRAGON) return true;
        if (t >= end) return false;
        // front, up, forward tilt around the middle or the feet, roll to the side, turn, width, height
        float front = 0f, side = 0f, up = 0f, tilt = 0f, roll = 0f, turn = 0f, wide = 1f, tall = 1f, pivot = 0f;
        float gone = 1f - Scene.in3(Scene.seg(t, end - 0.25f, end)), half = (float) Math.PI / 2f, pi = (float) Math.PI;
        switch (this) {
            case TIP -> { roll = half * land(Scene.seg(t, 0f, 0.42f)); up = 0.45f * w * roll / half; wide = tall = gone; }
            case CRUMBLE -> { tall = 1f - Scene.in3(Scene.seg(t, 0.02f, end)); wide = 1f + 0.1f * (1f - tall); }
            case SQUASH -> { float k = Scene.outBack(Scene.seg(t, 0f, 0.28f)); tall = Math.max(0.05f, 1f - 0.85f * k) * gone; wide = (1f + 0.5f * k) * gone; }
            case POP -> wide = tall = 1f + 0.18f * Scene.seg(t, 0f, end);
            case SWELL -> { float k = Scene.seg(t, 0f, end); wide = 1f + 0.35f * k * k + 0.04f * (float) Math.sin(t * 60f) * k; tall = 1f + 0.22f * k * k; }
            case SPIN -> { float k = Scene.seg(t, 0f, end); turn = k * k * 15f; up = 0.7f * h * k * k; wide = tall = 1f - Scene.in3(k); }
            case SINK -> { up = -(h + 0.2f) * s(t, 0.05f, end); side = 0.03f * (float) Math.sin(t * 45f); }
            case FLOAT -> { float k = Scene.seg(t, 0f, end); up = 1.3f * k * (0.4f + 0.6f * k); roll = 0.2f * (float) Math.sin(t * 5f); wide = tall = 1f - Scene.in3(k); }
            case IMPLODE -> { float k = Scene.in3(Scene.seg(t, 0f, end)); wide = 1f - k; tall = 1f + 0.25f * k; }
            case FLIP -> { float k = Scene.seg(t, 0f, 0.4f); roll = pi * Scene.smooth(k); up = 0.6f * (float) Math.sin(k * pi); pivot = h * 0.5f; wide = tall = gone; }
            case HOP -> { float k = Scene.seg(t, 0f, end); tilt = 2f * pi * Scene.smooth(k); up = 1.1f * (float) Math.sin(k * pi); pivot = h * 0.5f; wide = tall = 1f - Scene.in3(k); }
            case DIVE -> { float k = Scene.seg(t, 0f, end); tilt = 0.9f * pi * Scene.smooth(Scene.seg(k, 0f, 0.6f)); front = 0.7f * k; up = 3.2f * k - (4.2f + 1.6f * h) * k * k; pivot = h * 0.5f; }
            case ROLL -> { float k = Scene.seg(t, 0f, end); tilt = 4f * pi * k; front = 1.8f * k; pivot = h * 0.5f; wide = tall = 1f - Scene.in3(k); }
            case FLY -> { float k = Scene.seg(t, 0f, end); up = 3.4f * k * k; side = 0.25f * (float) Math.sin(t * 14f); wide = tall = 1f - Scene.in3(k); }
            case KNEEL -> { tilt = half * land(Scene.seg(t, 0f, 0.5f)); up = 0.3f * w * tilt / half; wide = tall = gone; }
            case SHAKE -> { float k = Scene.seg(t, 0f, end); side = 0.07f * k * (float) Math.sin(t * 75f); wide = tall = 1f - 0.15f * k; }
            case REAR -> { tilt = -0.7f * (float) Math.sin(Scene.seg(t, 0f, 0.55f) * pi); front = tilt * 0.3f; wide = tall = gone; }
            case FREEZE -> { }
            case SHRINK -> wide = tall = 1f - Scene.in3(Scene.seg(t, 0f, end));
            case FADE -> { float k = s(t, 0f, end); side = 0.8f * k; wide = 1f - k; tall = 1f + 0.15f * k; }
            case CHARGE -> { front = 1.2f * s(t, 0f, 0.35f); tilt = half * 0.9f * land(Scene.seg(t, 0.2f, 0.6f)); up = 0.25f * w * tilt; wide = tall = gone; }
            case MELT -> { float k = s(t, 0f, end); tall = 1f - 0.97f * k; wide = (1f + 0.45f * k) * gone; turn = 0.15f * (float) Math.sin(t * 9f); }
            case CHOP -> { tilt = 0.2f * s(t, 0f, 0.12f) - (half + 0.2f) * land(Scene.seg(t, 0.15f, 0.6f)); up = Math.max(0f, -tilt) * 0.25f * w; wide = tall = gone; }
            case WARDEN -> { float k = beat(t) * (t < out ? 1f : 0f); wide = 1f + 0.09f * k; tall = 1f + 0.05f * k; up = -(h + 0.3f) * s(t, out, end); }
            case WITHER -> { float k = Scene.seg(t, 0f, end); side = 0.12f * k * (float) Math.sin(t * 70f); wide = tall = 1f + 0.18f * k * k; }
            default -> { }
        }
        // a short squeeze right on the hit gives every move its snap
        float hit = (float) Math.sin(Scene.seg(t, 0f, 0.12f) * Math.PI) * 0.16f;
        wide *= 1f + hit;
        tall *= 1f - hit;
        if (wide <= 0.01f || tall <= 0.01f) return false;
        Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-yaw));
        m.method_22907(q);
        m.method_46416(side, up + pivot, front);
        m.method_22907(new Quaternionf().rotateY(turn).rotateX(tilt).rotateZ(roll));
        m.method_22905(wide, tall, wide);
        m.method_46416(0f, -pivot, 0f);
        m.method_22907(q.conjugate(new Quaternionf()));
        return true;
    }
}
