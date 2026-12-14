package hook.sky;

import java.util.Random;
import org.joml.Vector3f;

/** The sky of the world right now: glides from one look to the next and knows the colours the world needs. */
public final class SkyPaint {
    private final float[] now = new float[SkyLook.NUMBERS], goal = new float[SkyLook.NUMBERS];
    private final Vector3f tint = new Vector3f(1f);
    private boolean filled, works;
    private long last;
    private float turn;

    public void reset() {
        filled = false;
        works = false;
        SkyPainter.close();
    }

    /** @param sunAngle angle of the game's sun when the own one follows it, else NaN */
    public void update(SkyLook look, float sunAngle) {
        look.write(goal);
        if (!Float.isNaN(sunAngle)) {
            // the moon takes over when the sun is down
            double a = look.kind == SkyLook.MOON ? sunAngle + Math.PI : sunAngle;
            goal[16] = (float) -Math.sin(a) * 0.96f;
            goal[17] = (float) Math.cos(a) * 0.96f;
            goal[18] = 0.28f;
        }
        long t = System.nanoTime();
        float dt = filled ? Math.min(0.1f, (t - last) / 1.0e9f) : 0f;
        last = t;
        float k = filled ? 1f - (float) Math.exp(-5.5f * dt) : 1f;
        for (int i = 0; i < now.length; i++) now[i] += (goal[i] - now[i]) * k;
        now[23] = goal[23];
        float l = (float) Math.sqrt(now[16] * now[16] + now[17] * now[17] + now[18] * now[18]);
        if (l < 1e-3f) now[17] = l = 1f;
        for (int i = 16; i < 19; i++) now[i] /= l;
        turn = (float) ((turn + dt * now[35] * 0.0065) % (Math.PI * 2));
        filled = true;
    }

    public boolean world() {
        return works = filled && SkyPainter.world(now, turn);
    }

    public boolean works() {
        return works && filled;
    }

    public int horizon(float x, float z) {
        return SkyPainter.horizon(now, x, z);
    }

    public float light() {
        return Math.max(0.2f, Math.min(1f, now[44]));
    }

    /** White with a little of the sky in it. */
    public Vector3f lightColor() {
        float r = now[8] * 0.5f + now[4] * 0.5f, g = now[9] * 0.5f + now[5] * 0.5f, b = now[10] * 0.5f + now[6] * 0.5f, m = Math.max(0.08f, Math.max(r, Math.max(g, b)));
        float k = 0.3f;
        return tint.set(1f - k + k * r / m, 1f - k + k * g / m, 1f - k + k * b / m);
    }

    public int cloudTint() {
        float b = 0.35f + 0.65f * light();
        int out = 0;
        for (int i = 0; i < 3; i++) out = out << 8 | Math.round(Math.max(0f, Math.min(1f, (now[24 + i] * 0.6f + now[8 + i] * 0.4f) * b)) * 255f);
        return out;
    }

    /** A picture of a look for the menu, seen towards its sun. */
    public static float[] numbers(SkyLook look) {
        float[] v = new float[SkyLook.NUMBERS];
        look.write(v);
        return v;
    }

    private static int hsb(float h, float s, float b) {
        return java.awt.Color.HSBtoRGB(h, Math.max(0f, Math.min(1f, s)), Math.max(0f, Math.min(1f, b))) & 0xFFFFFF;
    }

    public static SkyLook random(Random r) {
        boolean night = r.nextBoolean();
        float h = r.nextFloat(), step = (r.nextBoolean() ? 1f : -1f) * (0.07f + 0.13f * r.nextFloat());
        SkyLook l = SkyLook.of(hsb(h, 0.75f, night ? 0.08f + 0.12f * r.nextFloat() : 0.6f + 0.3f * r.nextFloat()), hsb(h + step, 0.6f, night ? 0.2f + 0.2f * r.nextFloat() : 0.9f), hsb(h + step * 2.1f, night ? 0.65f : 0.35f, night ? 0.4f + 0.3f * r.nextFloat() : 1f));
        int kind = night ? r.nextInt(3) == 0 ? SkyLook.PLANET : SkyLook.MOON : SkyLook.SUN;
        float warm = h + step * 2.6f;
        l.body(kind, hsb(warm, kind == SkyLook.PLANET ? 0.5f : 0.18f, 1f), kind == SkyLook.SUN ? 3f + 4f * r.nextFloat() : 4f + 8f * r.nextFloat(), r.nextInt(360), 8f + 40f * r.nextFloat());
        l.glow(hsb(warm, 0.55f, 1f), night ? 0.4f + 0.4f * r.nextFloat() : 0.6f + 0.6f * r.nextFloat());
        l.stars(night ? 0.7f + 0.5f * r.nextFloat() : r.nextInt(3) == 0 ? 0.25f : 0f, 1f);
        l.galaxy(night && r.nextInt(3) > 0 ? 0.3f + 0.7f * r.nextFloat() : 0f, hsb(h + step * 2f, 0.7f, 1f), hsb(h - step * 2f, 0.65f, 1f));
        l.aurora(night && r.nextInt(3) == 0 ? 0.6f + 0.5f * r.nextFloat() : 0f, hsb(h + 0.35f, 0.8f, 1f), hsb(h + 0.6f, 0.65f, 1f));
        l.clouds(r.nextInt(4) == 0 ? 0f : 0.25f + 0.4f * r.nextFloat(), night ? hsb(h + step, 0.4f, 0.4f) : hsb(h + step * 2f, 0.14f, 1f));
        return l.extra(0.3f + 0.2f * r.nextFloat(), night ? r.nextFloat() : 0f, night ? 0.4f : 0f, night ? 0.6f : 1f);
    }
}
