package hook.killfx;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Moves the two big spirits: the grandmaster takes the same poses as a player, the dragon follows a path. */
final class Spirit {
    private Spirit() {
    }

    private static final float D = (float) Math.PI / 180f;
    // where the joints of the model are, left side (right is mirrored); looking towards +Z
    private static final Vector3f HIP = new Vector3f(0f, 0.95f, 0f), SPINE = new Vector3f(0f, 1.06f, 0f), CHEST = new Vector3f(0f, 1.22f, -0.02f), NECK = new Vector3f(0f, 1.5f, -0.035f),
        SHOULDER = new Vector3f(0.185f, 1.43f, -0.04f), ELBOW = new Vector3f(0.315f, 1.15f, -0.045f), WRIST = new Vector3f(0.415f, 0.93f, 0.045f),
        THIGH = new Vector3f(0.095f, 0.93f, 0f), KNEE = new Vector3f(0.12f, 0.5f, 0.015f), ANKLE = new Vector3f(0.125f, 0.09f, -0.04f);

    /** Bones of the grandmaster for a pose of {@link Body}, three rows each. */
    static float[] monk(float[] p) {
        float[] out = new float[12 * 12];
        Matrix4f root = new Matrix4f().translate(0f, p[22] * 0.056f, 0f);
        Matrix4f hip = bend(root, HIP, p, 3, 0.2f), spine = bend(hip, SPINE, p, 3, 0.4f), chest = bend(spine, CHEST, p, 3, 0.4f), head = bend(chest, NECK, p, 0, 1f);
        put(out, 0, hip);
        put(out, 1, spine);
        put(out, 2, chest);
        put(out, 3, head);
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? -1f : 1f;
            limb(out, 4 + i * 2, chest, SHOULDER, ELBOW, WRIST, p, i == 0 ? 6 : 10, side, -1f);
            limb(out, 8 + i * 2, root, THIGH, KNEE, ANKLE, p, i == 0 ? 14 : 18, side, 1f);
        }
        return out;
    }

    private static Matrix4f bend(Matrix4f parent, Vector3f at, float[] p, int i, float share) {
        return new Matrix4f(parent).translate(at).rotateY(p[i + 1] * D * share).rotateX(p[i] * D * share).rotateZ(p[i + 2] * D * share).translate(-at.x, -at.y, -at.z);
    }

    private static void limb(float[] out, int bone, Matrix4f parent, Vector3f a, Vector3f b, Vector3f c, float[] p, int i, float side, float fold) {
        Vector3f top = new Vector3f(a.x * side, a.y, a.z), mid = new Vector3f(b.x * side, b.y, b.z), end = new Vector3f(c.x * side, c.y, c.z), down = new Vector3f(0f, -1f, 0f);
        Matrix4f m = new Matrix4f(parent).translate(top).rotateY(-side * p[i + 1] * D).rotateX(-p[i] * D).rotateZ(side * p[i + 2] * D);
        put(out, bone, new Matrix4f(m).rotate(new Quaternionf().rotationTo(new Vector3f(mid).sub(top), down)).translate(-top.x, -top.y, -top.z));
        m.translate(0f, -mid.distance(top), 0f).rotateX(fold * p[i + 3] * D).rotate(new Quaternionf().rotationTo(new Vector3f(end).sub(mid), down)).translate(-mid.x, -mid.y, -mid.z);
        put(out, bone + 1, m);
    }

    private static void put(float[] o, int bone, Matrix4f m) {
        int i = bone * 12;
        o[i] = m.m00(); o[i + 1] = m.m10(); o[i + 2] = m.m20(); o[i + 3] = m.m30();
        o[i + 4] = m.m01(); o[i + 5] = m.m11(); o[i + 6] = m.m21(); o[i + 7] = m.m31();
        o[i + 8] = m.m02(); o[i + 9] = m.m12(); o[i + 10] = m.m22(); o[i + 11] = m.m32();
    }

    /** A smooth line through points, measured by its length. */
    static final class Path {
        private final Vector3f[] at;
        final float step, length;

        Path(float[]... p) {
            java.util.List<Vector3f> fine = new java.util.ArrayList<>();
            for (int i = 0; i < p.length - 1; i++) {
                float[] a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(p.length - 1, i + 2)];
                for (int k = 0; k < 24; k++) {
                    float t = k / 24f, t2 = t * t, t3 = t2 * t;
                    float[] q = new float[3];
                    for (int j = 0; j < 3; j++) q[j] = 0.5f * (2f * b[j] + (c[j] - a[j]) * t + (2f * a[j] - 5f * b[j] + 4f * c[j] - d[j]) * t2 + (3f * b[j] - a[j] - 3f * c[j] + d[j]) * t3);
                    fine.add(new Vector3f(q[0], q[1], q[2]));
                }
            }
            float[] last = p[p.length - 1];
            fine.add(new Vector3f(last[0], last[1], last[2]));
            float all = 0f;
            for (int i = 1; i < fine.size(); i++) all += fine.get(i).distance(fine.get(i - 1));
            length = all;
            at = new Vector3f[400];
            step = all / (at.length - 1);
            int i = 0;
            float before = 0f, len = fine.get(0).distance(fine.get(1));
            for (int k = 0; k < at.length; k++) {
                float want = k * step;
                while (want > before + len && i < fine.size() - 2) {
                    before += len;
                    i++;
                    len = fine.get(i).distance(fine.get(i + 1));
                }
                at[k] = new Vector3f(fine.get(i)).lerp(fine.get(i + 1), len < 1e-6f ? 0f : Math.min(1f, (want - before) / len));
            }
        }

        /** Goes straight on beyond both ends. */
        Vector3f get(float s) {
            float k = s / step;
            int i = Math.max(0, Math.min(at.length - 2, (int) Math.floor(k)));
            return new Vector3f(at[i]).lerp(at[i + 1], k - i);
        }
    }

    private static final int BONES = 44;
    private static final float GAP = 0.3f;

    /** Bones of the dragon with its head at this length of the path. */
    static float[] dragon(Path path, float head, float size, float t, float jaw) {
        float[] out = new float[(BONES + 1) * 12];
        Vector3f up = new Vector3f(0f, 1f, 0f);
        for (int i = 0; i < BONES; i++) {
            float s = head - i * GAP * size, wave = Math.min(1f, i / 8f) * 0.16f * size;
            Vector3f p = path.get(s), z = path.get(s + 0.35f).sub(path.get(s - 0.35f)).normalize();
            Vector3f x = new Vector3f(up).cross(z);
            if (x.lengthSquared() < 0.02f) x.set(1f, 0f, 0f);
            x.normalize();
            // carries the last direction on, so it never flips over
            up = new Vector3f(z).cross(x).normalize();
            Vector3f aim = new Vector3f(up).lerp(new Vector3f(0f, 1f, 0f), 0.12f);
            p.fma(wave * Scene.sin(t * 7f - i * 0.55f), x).fma(wave * 0.6f * Scene.cos(t * 5f - i * 0.4f), up);
            Matrix4f m = new Matrix4f(x.x, x.y, x.z, 0f, up.x, up.y, up.z, 0f, z.x, z.y, z.z, 0f, p.x, p.y, p.z, 1f).scale(size).translate(0f, 0f, i * GAP);
            put(out, i, m);
            if (i == 0) put(out, BONES, new Matrix4f(m).translate(0f, -0.12f, 0.05f).rotateX(jaw).translate(0f, 0.12f, -0.05f));
            up = aim;
        }
        return out;
    }
}
