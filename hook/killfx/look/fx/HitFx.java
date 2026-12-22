package hook.killfx.look.fx;

public final class HitFx {
   public static final String[] STYLES = new String[]{"Slash", "Cross Slash", "Impact Star", "Shockwave", "Shatter", "Thunder", "Ink Splash", "Crit Burst"};
   public static final float[] LIFE = new float[]{0.42F, 0.5F, 0.34F, 0.55F, 0.95F, 0.42F, 0.85F, 0.42F};
   static final int P_GLOW = 0;
   static final int P_SLASH = 1;
   static final int P_SPIKE = 2;
   static final int P_RING = 3;
   static final int P_STREAK = 4;
   static final int P_LINE = 5;
   static final int P_SHARD = 6;
   static final int P_BLOT = 7;
   static final int P_BURST = 8;
   private static float px;
   private static float py;
   private static float pz;
   private static float sc;
   private static float[] c1;
   private static float[] c2;

   private HitFx() {
   }

   public static void build(
      VertexSink out,
      int style,
      float x,
      float y,
      float z,
      float[] dir,
      float age,
      float seed,
      boolean crit,
      float size,
      float[] col1,
      float[] col2,
      float[] right,
      float[] up,
      float opacity
   ) {
      if (style >= 0 && style < STYLES.length && !(age < 0.0F) && !(age > LIFE[style])) {
         FxPrims.begin(out, right, up);
         px = x;
         py = y;
         pz = z;
         c1 = col1;
         c2 = col2;
         sc = size * (crit ? 1.25F : 1.0F);
         float n = age / LIFE[style];
         switch (style) {
            case 0:
               slash(age, n, seed, 0.0F, opacity, crit);
               break;
            case 1:
               slash(age, n, seed, 0.0F, opacity, crit);
               slash(age - 0.07F, (age - 0.07F) / LIFE[1], seed + 3.7F, (float) (Math.PI / 2), opacity, crit);
               break;
            case 2:
               impactStar(age, n, seed, opacity, crit);
               break;
            case 3:
               shockwave(age, n, seed, dir, opacity, crit);
               break;
            case 4:
               shatter(age, n, seed, dir, opacity);
               break;
            case 5:
               thunder(age, n, seed, opacity, crit);
               break;
            case 6:
               ink(age, n, seed, opacity);
               break;
            case 7:
               critBurst(age, n, seed, opacity);
         }
      }
   }

   private static float sz(float a, float b) {
      return pz + FxPrims.R[2] * a + FxPrims.U[2] * b;
   }

   private static void slash(float age, float n, float seed, float extraAng, float op, boolean crit) {
      if (!(age < 0.0F) && !(n > 1.0F)) {
         float tilt = (FxPrims.hash(seed) - 0.5F) * 1.1F + (FxPrims.hash(seed * 3.1F) > 0.5F ? 0.65F : -0.65F) + extraAng;
         float radius = 1.05F * sc;
         float span = 2.2F;
         float W = 0.36F * sc * (crit ? 1.2F : 1.0F);
         float nx = (float)Math.cos(tilt + (Math.PI / 2));
         float ny = (float)Math.sin(tilt + (Math.PI / 2));
         float cxx = -nx * radius;
         float cyy = -ny * radius;
         int N = 22;
         float fade = 1.0F - FxPrims.smooth(0.55F, 1.0F, n);

         for (int i = 0; i < N; i++) {
            float u0 = (float)i / N;
            float u1 = (float)(i + 1) / N;
            float a0 = tilt + (u0 - 0.5F) * span + (float) (Math.PI / 2);
            float a1 = tilt + (u1 - 0.5F) * span + (float) (Math.PI / 2);
            float w0 = W * (float)Math.pow(Math.sin(Math.PI * u0), 0.7) + 0.01F;
            float w1 = W * (float)Math.pow(Math.sin(Math.PI * u1), 0.7) + 0.01F;
            float ox0 = cxx + (float)Math.cos(a0) * radius;
            float oy0 = cyy + (float)Math.sin(a0) * radius;
            float ox1 = cxx + (float)Math.cos(a1) * radius;
            float oy1 = cyy + (float)Math.sin(a1) * radius;
            float ix0 = cxx + (float)Math.cos(a0) * (radius - w0);
            float iy0 = cyy + (float)Math.sin(a0) * (radius - w0);
            float ix1 = cxx + (float)Math.cos(a1) * (radius - w1);
            float iy1 = cyy + (float)Math.sin(a1) * (radius - w1);
            FxPrims.mixColor(c1, c2, u0);
            FxPrims.tri(
               sx(ix0, iy0),
               sy(ix0, iy0),
               sz(ix0, iy0),
               u0,
               -1.0F,
               sx(ox0, oy0),
               sy(ox0, oy0),
               sz(ox0, oy0),
               u0,
               1.0F,
               sx(ox1, oy1),
               sy(ox1, oy1),
               sz(ox1, oy1),
               u1,
               1.0F,
               op * fade,
               1,
               n
            );
            FxPrims.tri(
               sx(ix0, iy0),
               sy(ix0, iy0),
               sz(ix0, iy0),
               u0,
               -1.0F,
               sx(ox1, oy1),
               sy(ox1, oy1),
               sz(ox1, oy1),
               u1,
               1.0F,
               sx(ix1, iy1),
               sy(ix1, iy1),
               sz(ix1, iy1),
               u1,
               -1.0F,
               op * fade,
               1,
               n
            );
         }

         float f = 1.0F - FxPrims.smooth(0.0F, 0.45F, n);
         flash(n, (0.35F + 0.25F * f) * sc, op * f * 0.9F, c1, 0.6F);
         sparks(age, seed, 7, 3.2F, 0.28F, op, tilt);
      }
   }

   public static int style(String name) {
      if (name != null) {
         for (int i = 0; i < STYLES.length; i++) {
            if (STYLES[i].equalsIgnoreCase(name)) {
               return i;
            }
         }
      }

      return -1;
   }

   private static void sparks(float age, float seed, int count, float speed, float life, float op, float bias) {
      for (int i = 0; i < count; i++) {
         float h1 = FxPrims.hash(seed * 4.1F + i * 1.3F);
         float h2 = FxPrims.hash(seed + i * 2.71F);
         float lf = life * (0.6F + 0.8F * h2);
         if (!(age > lf)) {
            float a = bias + (float)((h1 - 0.5F) * Math.PI * 2.0);
            float sp = speed * (0.5F + h2) * sc;
            float vx = (float)Math.cos(a) * sp;
            float vy = (float)Math.sin(a) * sp;
            float t1 = age;
            float t0 = Math.max(0.0F, age - 0.05F);
            float x1 = vx * t1 * (1.0F - t1 * 1.2F);
            float y1 = vy * t1 * (1.0F - t1 * 1.2F) - 3.0F * t1 * t1;
            float x0 = vx * t0 * (1.0F - t0 * 1.2F);
            float y0 = vy * t0 * (1.0F - t0 * 1.2F) - 3.0F * t0 * t0;
            float f = 1.0F - age / lf;
            FxPrims.mixColor(c1, c2, h1);
            FxPrims.whiten(0.55F);
            FxPrims.line(sx(x0, y0), sy(x0, y0), sz(x0, y0), sx(x1, y1), sy(x1, y1), sz(x1, y1), 0.04F * sc, op * f, 4, 0.0F);
         }
      }
   }

   private static float sx(float a, float b) {
      return px + FxPrims.R[0] * a + FxPrims.U[0] * b;
   }

   private static float sy(float a, float b) {
      return py + FxPrims.R[1] * a + FxPrims.U[1] * b;
   }

   private static void ink(float age, float n, float seed, float op) {
      float grow = FxPrims.smooth(0.0F, 0.12F, age);
      float fade = 1.0F - FxPrims.smooth(0.55F, 1.0F, n);
      FxPrims.color(c1);
      FxPrims.billRot(px, py, pz, (0.7F + 0.2F * grow) * sc * grow, FxPrims.hash(seed) * 6.28F, op * fade, 7, FxPrims.hash(seed * 2.1F) * 100.0F);
      FxPrims.color(c2);
      FxPrims.billRot(px, py, pz, 0.42F * sc * grow, FxPrims.hash(seed + 1.0F) * 6.28F, op * fade * 0.85F, 7, FxPrims.hash(seed * 3.7F) * 100.0F + 7.0F);
      int D = 11;

      for (int i = 0; i < D; i++) {
         float h1 = FxPrims.hash(seed + i * 2.9F);
         float h2 = FxPrims.hash(seed * 1.3F + i * 1.1F);
         float a = (float)(h1 * Math.PI * 2.0);
         float sp = (1.8F + 2.6F * h2) * sc;
         float t = Math.min(age, 0.22F);
         float r = 0.2F * sc + sp * t * (1.0F - t * 1.6F);
         float x = (float)Math.cos(a) * r;
         float y = (float)Math.sin(a) * r - 1.5F * t * t;
         float s = (0.05F + 0.07F * FxPrims.hash(seed + i * 5.5F)) * sc;
         FxPrims.color(i % 3 == 0 ? c2 : c1);
         if (age < 0.22F) {
            float tail = s * 3.5F * (1.0F - age / 0.22F) + s;
            float ca = (float)Math.cos(a);
            float sa = (float)Math.sin(a);
            FxPrims.line(
               sx(x - ca * tail, y - sa * tail),
               sy(x - ca * tail, y - sa * tail),
               sz(x - ca * tail, y - sa * tail),
               sx(x, y),
               sy(x, y),
               sz(x, y),
               s * 2.0F,
               op * fade,
               4,
               1.0F
            );
         } else {
            FxPrims.billRot(sx(x, y), sy(x, y), sz(x, y), s * 1.4F, h2 * 6.28F, op * fade, 7, h1 * 100.0F);
         }
      }
   }

   private static void shockwave(float age, float n, float seed, float[] dir, float op, boolean crit) {
      float dx = dir[0];
      float dy = dir[1];
      float dz = dir[2];
      float ax = dz;
      float ay = 0.0F;
      float az = -dx;
      float al = (float)Math.sqrt(ax * ax + az * az);
      if (al < 1.0E-4F) {
         ax = FxPrims.R[0];
         ay = FxPrims.R[1];
         az = FxPrims.R[2];
         al = 1.0F;
      }

      ax /= al;
      az /= al;
      float bx = ay * dz - az * dy;
      float by = az * dx - ax * dz;
      float bz = ax * dy - ay * dx;
      float e1 = FxPrims.smooth(0.0F, 1.0F, (float)Math.pow(n, 0.6));
      FxPrims.color(c1);
      FxPrims.whiten(0.2F);
      FxPrims.plane(px, py, pz, ax, ay, az, bx, by, bz, (0.25F + 1.6F * e1) * sc, (0.25F + 1.6F * e1) * sc, op * (1.0F - n), 3, n);
      float e2 = FxPrims.smooth(0.0F, 1.0F, (float)Math.pow(Math.max(0.0F, n - 0.08F) / 0.92F, 0.8));
      FxPrims.color(c2);
      FxPrims.plane(px, py, pz, ax, ay, az, bx, by, bz, (0.2F + 1.05F * e2) * sc, (0.2F + 1.05F * e2) * sc, op * (1.0F - n) * 0.8F, 3, Math.min(1.0F, n * 1.3F));
      int N = crit ? 16 : 12;

      for (int i = 0; i < N; i++) {
         float a = (float)(i * Math.PI * 2.0 / N) + FxPrims.hash(seed + i) * 0.4F;
         float ca = (float)Math.cos(a);
         float sa = (float)Math.sin(a);
         float vx = ax * ca + bx * sa;
         float vy = ay * ca + by * sa;
         float vz = az * ca + bz * sa;
         float sp = (2.2F + 2.0F * FxPrims.hash(seed * 2.3F + i)) * sc;
         float r1 = 0.15F * sc + sp * age;
         float r0 = Math.max(0.1F * sc, r1 - (0.25F + 0.2F * FxPrims.hash(seed + i * 3.0F)) * sc * (1.0F - n));
         float gy = -2.5F * age * age;
         FxPrims.mixColor(c1, c2, FxPrims.hash(seed + i * 1.9F));
         FxPrims.whiten(0.4F);
         FxPrims.line(px + vx * r0, py + vy * r0 + gy * 0.6F, pz + vz * r0, px + vx * r1, py + vy * r1 + gy, pz + vz * r1, 0.05F * sc, op * (1.0F - n), 4, 0.0F);
      }

      flash(n, 0.55F * sc, op * (1.0F - FxPrims.smooth(0.0F, 0.4F, n)), c1, 0.7F);
   }

   private static void thunder(float age, float n, float seed, float op, boolean crit) {
      float slot = (float)Math.floor(age * 22.0F);
      float flick = 0.65F + 0.35F * FxPrims.hash(seed + slot * 1.37F);
      float fade = 1.0F - FxPrims.smooth(0.5F, 1.0F, n);
      int bolts = crit ? 6 : 4;

      for (int b = 0; b < bolts; b++) {
         float a = (float)(b * Math.PI * 2.0 / bolts) + (FxPrims.hash(seed + b) - 0.5F) * 1.2F;
         float L = (0.7F + 0.7F * FxPrims.hash(seed + b * 2.2F)) * sc * FxPrims.smooth(0.0F, 0.08F, age);
         bolt(0.0F, 0.0F, a, L, 8, seed + b * 17.0F + slot * 3.1F, 0.06F * sc, op * fade * flick, 1);
      }

      flash(n, 0.6F * sc, op * fade * flick, c1, 0.85F);
      sparks(age, seed, 8, 3.6F, 0.2F, op, 0.0F);
   }

   private static void bolt(float x0, float y0, float a, float L, int segs, float sd, float w, float op, int depth) {
      float lx = x0;
      float ly = y0;
      float ca = (float)Math.cos(a);
      float sa = (float)Math.sin(a);

      for (int s = 1; s <= segs; s++) {
         float t = (float)s / segs;
         float off = (FxPrims.hash(sd + s * 1.91F) - 0.5F) * 0.22F * sc * (s == segs ? 0.3F : 1.0F);
         float nx = x0 + ca * L * t - sa * off;
         float ny = y0 + sa * L * t + ca * off;
         FxPrims.mixColor(c1, c2, t * 0.6F);
         FxPrims.line(sx(lx, ly), sy(lx, ly), sz(lx, ly), sx(nx, ny), sy(nx, ny), sz(nx, ny), w * (1.1F - t * 0.6F), op, 5, 0.55F);
         if (depth > 0 && s == segs / 2 && FxPrims.hash(sd * 2.7F) > 0.35F) {
            bolt(nx, ny, a + (FxPrims.hash(sd * 3.3F) - 0.5F) * 1.6F, L * 0.45F, 4, sd * 1.7F + 5.0F, w * 0.6F, op * 0.8F, depth - 1);
         }

         lx = nx;
         ly = ny;
      }
   }

   private static void flash(float n, float size, float alpha, float[] c, float hot) {
      FxPrims.color(c);
      FxPrims.whiten(hot);
      FxPrims.bill(px, py, pz, size, alpha, 0, 0.0F);
   }

   private static void impactStar(float age, float n, float seed, float op, boolean crit) {
      float grow = FxPrims.smooth(0.0F, 0.18F, n);
      float shrink = 1.0F - FxPrims.smooth(0.35F, 1.0F, n);
      int N = crit ? 14 : 11;

      for (int i = 0; i < N; i++) {
         float a = (float)(i * Math.PI * 2.0 / N) + (FxPrims.hash(seed + i) - 0.5F) * 0.35F;
         float L = (0.55F + 0.75F * FxPrims.hash(seed * 1.7F + i * 2.3F)) * sc * (0.3F + 0.7F * grow) * (0.6F + 0.4F * shrink);
         float r0 = 0.05F * sc * grow;
         float ca = (float)Math.cos(a);
         float sa = (float)Math.sin(a);
         float w = (0.11F + 0.08F * FxPrims.hash(seed + i * 5.1F)) * sc;
         FxPrims.mixColor(c1, c2, FxPrims.hash(seed + i * 0.7F));
         FxPrims.line(
            sx(ca * r0, sa * r0),
            sy(ca * r0, sa * r0),
            sz(ca * r0, sa * r0),
            sx(ca * (r0 + L), sa * (r0 + L)),
            sy(ca * (r0 + L), sa * (r0 + L)),
            sz(ca * (r0 + L), sa * (r0 + L)),
            w,
            op * shrink,
            2,
            0.0F
         );
      }

      flash(n, (0.5F + 0.4F * grow) * sc, op * (1.0F - FxPrims.smooth(0.0F, 0.85F, n)), c2, 0.75F);
      FxPrims.color(c1);
      FxPrims.whiten(0.3F);
      float rr = (0.35F + 1.3F * FxPrims.smooth(0.0F, 1.0F, n)) * sc;
      FxPrims.bill(px, py, pz, rr, op * (1.0F - n), 3, n);
   }

   private static void shatter(float age, float n, float seed, float[] dir, float op) {
      float reveal = FxPrims.smooth(0.0F, 0.09F, age);
      float fade = 1.0F - FxPrims.smooth(0.45F, 1.0F, n);
      int cracks = 7;
      float[][] tips = new float[cracks][];

      for (int i = 0; i < cracks; i++) {
         float a = (float)(i * Math.PI * 2.0 / cracks) + (FxPrims.hash(seed + i) - 0.5F) * 0.6F;
         float L = (0.85F + 0.6F * FxPrims.hash(seed * 1.3F + i)) * sc * reveal;
         float lx = 0.0F;
         float ly = 0.0F;
         int segs = 5;

         for (int s = 1; s <= segs; s++) {
            float t = (float)s / segs;
            float jit = (FxPrims.hash(seed + i * 9.1F + s * 1.7F) - 0.5F) * 0.32F;
            float ca = (float)Math.cos(a + jit);
            float sa = (float)Math.sin(a + jit);
            float nx = ca * L * t;
            float ny = sa * L * t;
            FxPrims.color(c1);
            FxPrims.whiten(0.65F);
            FxPrims.line(sx(lx, ly), sy(lx, ly), sz(lx, ly), sx(nx, ny), sy(nx, ny), sz(nx, ny), 0.06F * (1.25F - t) * sc, op * fade, 5, 0.6F);
            lx = nx;
            ly = ny;
            if (s == 2 && tips[i] == null) {
               tips[i] = new float[]{nx, ny};
            }
         }
      }

      for (int i = 0; i < cracks; i++) {
         float[] a = tips[i];
         float[] b = tips[(i + 1) % cracks];
         if (a != null && b != null && !(FxPrims.hash(seed + i * 4.4F) < 0.35F)) {
            FxPrims.color(c1);
            FxPrims.whiten(0.5F);
            FxPrims.line(sx(a[0], a[1]), sy(a[0], a[1]), sz(a[0], a[1]), sx(b[0], b[1]), sy(b[0], b[1]), sz(b[0], b[1]), 0.04F * sc, op * fade * 0.8F, 5, 0.3F);
         }
      }

      flash(n, 0.4F * sc, op * (1.0F - FxPrims.smooth(0.0F, 0.25F, n)), c1, 0.8F);
      int S = 12;

      for (int i = 0; i < S; i++) {
         float h1 = FxPrims.hash(seed + i * 3.3F);
         float h2 = FxPrims.hash(seed * 1.9F + i);
         float h3 = FxPrims.hash(seed + i * 7.7F);
         float a = (float)(h1 * Math.PI * 2.0);
         float sp = (1.6F + 2.4F * h2) * sc;
         float vx = (float)Math.cos(a) * sp;
         float vy = (float)Math.sin(a) * sp + 1.6F;
         float ox = vx * age;
         float oy = vy * age - 4.9F * age * age;
         float back = -(0.5F + h3) * age * sc;
         float cx = sx(ox, oy) - dir[0] * back;
         float cy = sy(ox, oy) - dir[1] * back;
         float cz = sz(ox, oy) - dir[2] * back;
         float spin = age * (8.0F + 10.0F * h3) + h1 * 6.0F;
         float s = (0.09F + 0.1F * h2) * sc * (1.0F - 0.5F * n);
         float glint = (float)Math.pow(Math.abs(Math.sin(spin * 1.3F)), 8.0);
         FxPrims.color(c1);
         FxPrims.whiten(0.55F);
         float c = (float)Math.cos(spin);
         float si = (float)Math.sin(spin);
         float[] p0 = new float[]{c * s, si * s};
         float[] p1 = new float[]{(float)Math.cos(spin + 2.3) * s * 0.8F, (float)Math.sin(spin + 2.3) * s * 0.8F};
         float[] p2 = new float[]{(float)Math.cos(spin + 4.1) * s * 0.6F, (float)Math.sin(spin + 4.1) * s * 0.6F};
         float sq = (float)Math.cos(spin * 0.7F);
         FxPrims.tri(
            cx + FxPrims.R[0] * p0[0] + FxPrims.U[0] * p0[1] * sq,
            cy + FxPrims.R[1] * p0[0] + FxPrims.U[1] * p0[1] * sq,
            cz + FxPrims.R[2] * p0[0] + FxPrims.U[2] * p0[1] * sq,
            0.0F,
            0.0F,
            cx + FxPrims.R[0] * p1[0] + FxPrims.U[0] * p1[1] * sq,
            cy + FxPrims.R[1] * p1[0] + FxPrims.U[1] * p1[1] * sq,
            cz + FxPrims.R[2] * p1[0] + FxPrims.U[2] * p1[1] * sq,
            1.0F,
            0.0F,
            cx + FxPrims.R[0] * p2[0] + FxPrims.U[0] * p2[1] * sq,
            cy + FxPrims.R[1] * p2[0] + FxPrims.U[1] * p2[1] * sq,
            cz + FxPrims.R[2] * p2[0] + FxPrims.U[2] * p2[1] * sq,
            0.0F,
            1.0F,
            op * (1.0F - FxPrims.smooth(0.6F, 1.0F, n)),
            6,
            glint
         );
      }
   }

   private static void critBurst(float age, float n, float seed, float op) {
      float pop = n < 0.18F ? FxPrims.smooth(0.0F, 0.18F, n) * 1.18F : 1.18F - 0.18F * FxPrims.smooth(0.18F, 0.32F, n);
      float out = 1.0F - FxPrims.smooth(0.62F, 1.0F, n);
      float s = 0.62F * sc * pop * (0.6F + 0.4F * out);
      FxPrims.color(c2);
      FxPrims.billRot(px, py, pz, s, (FxPrims.hash(seed) - 0.5F) * 0.6F, op * out, 8, FxPrims.hash(seed * 1.7F) * 50.0F);
      int L = 16;

      for (int i = 0; i < L; i++) {
         float a = (float)(i * Math.PI * 2.0 / L) + FxPrims.hash(seed + i) * 0.3F;
         float r0 = (0.75F + 0.25F * FxPrims.hash(seed + i * 3.0F)) * sc + n * 0.6F * sc;
         float r1 = r0 + (0.25F + 0.3F * FxPrims.hash(seed + i * 7.0F)) * sc * (1.0F - n);
         float ca = (float)Math.cos(a);
         float sa = (float)Math.sin(a);
         FxPrims.color(c1);
         FxPrims.whiten(0.5F);
         FxPrims.line(
            sx(ca * r0, sa * r0),
            sy(ca * r0, sa * r0),
            sz(ca * r0, sa * r0),
            sx(ca * r1, sa * r1),
            sy(ca * r1, sa * r1),
            sz(ca * r1, sa * r1),
            0.035F * sc,
            op * out * FxPrims.smooth(0.02F, 0.12F, n),
            2,
            0.0F
         );
      }
   }
}
