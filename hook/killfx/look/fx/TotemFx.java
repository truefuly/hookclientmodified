package hook.killfx.look.fx;

public final class TotemFx {
   public static final String[] STYLES = new String[]{"Ascension", "Shockwave", "Halo Burst", "Rune Circle", "Supernova", "Soul Spiral"};
   public static final float[] LIFE = new float[]{1.9F, 1.3F, 1.7F, 2.2F, 1.4F, 2.0F};
   static final int P_GLOW = 0;
   static final int P_RING = 1;
   static final int P_PILLAR = 2;
   static final int P_RIBBON = 3;
   static final int P_SPARK = 4;
   static final int P_RUNE = 5;
   static final int P_SHARD = 6;
   static final int P_RAY = 7;
   private static float bx;
   private static float by;
   private static float bz;
   private static float H;
   private static float S;
   private static float[] c1;
   private static float[] c2;

   private TotemFx() {
   }

   public static void build(
      VertexSink out,
      int style,
      float x,
      float y,
      float z,
      float height,
      float age,
      float seed,
      float size,
      float[] col1,
      float[] col2,
      float[] right,
      float[] up,
      float opacity
   ) {
      if (style >= 0 && style < STYLES.length && !(age < 0.0F) && !(age > LIFE[style])) {
         FxPrims.begin(out, right, up);
         bx = x;
         by = y;
         bz = z;
         H = height;
         S = size;
         c1 = col1;
         c2 = col2;
         float n = age / LIFE[style];
         switch (style) {
            case 0:
               ascension(age, n, seed, opacity);
               break;
            case 1:
               shockwave(age, n, seed, opacity);
               break;
            case 2:
               halo(age, n, seed, opacity);
               break;
            case 3:
               runes(age, n, seed, opacity);
               break;
            case 4:
               supernova(age, n, seed, opacity);
               break;
            case 5:
               spiral(age, n, seed, opacity);
         }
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

      return 0;
   }

   private static void halo(float age, float n, float seed, float op) {
      float hy = (H + 0.32F) * S;
      float grow = FxPrims.smooth(0.0F, 0.18F, n);
      float brk = FxPrims.smooth(0.42F, 0.55F, n);
      FxPrims.color(c1);
      FxPrims.whiten(0.25F);
      float hr = (0.4F + 0.1F * grow + 0.5F * brk) * S;
      FxPrims.plane(bx, by + hy + 0.25F * brk * S, bz, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, hr, hr, op * grow * (1.0F - brk), 1, 0.0F);
      FxPrims.bill(bx, by + hy + 0.25F * brk * S, bz, hr * 0.9F, op * 0.35F * grow * (1.0F - brk), 1, 0.1F);
      FxPrims.color(c2);
      FxPrims.whiten(0.6F);
      FxPrims.bill(bx, by + hy, bz, (0.3F + 0.25F * grow) * S, op * 0.6F * grow * (1.0F - FxPrims.smooth(0.3F, 0.6F, n)), 0, 0.0F);
      FxPrims.color(c1);
      FxPrims.whiten(0.3F);
      pillar(0.36F * S, 0.48F * S, 0.0F, hy, op * 0.45F * grow * (1.0F - FxPrims.smooth(0.35F, 0.8F, n)), 1.0F - n);
      if (brk > 0.0F) {
         int N = 16;
         float t = Math.max(0.0F, age - 0.42F * LIFE[2]);

         for (int i = 0; i < N; i++) {
            double a = i * Math.PI * 2.0 / N + FxPrims.hash(seed + i) * 0.3F;
            float sp = (0.6F + 0.9F * FxPrims.hash(seed * 3.1F + i)) * S;
            float r = hr * 0.9F + sp * t;
            float y = hy + 0.25F * S + (0.8F * FxPrims.hash(seed + i * 1.3F) - 4.5F * t) * t * S;
            FxPrims.mixColor(c1, c2, FxPrims.hash(seed + i * 0.9F));
            FxPrims.whiten(0.4F);
            FxPrims.billRot(
               bx + (float)Math.cos(a) * r,
               by + y,
               bz + (float)Math.sin(a) * r,
               (0.07F + 0.05F * FxPrims.hash(seed + i * 7.0F)) * S,
               t * (5.0F + 4.0F * FxPrims.hash(seed + i)),
               op * (1.0F - FxPrims.smooth(0.7F, 1.0F, n)),
               6,
               0.0F
            );
         }
      }

      sparks(age * 0.8F, n, seed, 10, op * (1.0F - FxPrims.smooth(0.5F, 1.0F, n)));
   }

   private static void sparks(float age, float n, float seed, int count, float op) {
      for (int i = 0; i < count; i++) {
         float h = FxPrims.hash(seed + i * 1.37F);
         float h2 = FxPrims.hash(seed * 2.1F + i * 0.71F);
         float h3 = FxPrims.hash(seed + i * 4.3F);
         float delay = h3 * 0.35F;
         float t = age - delay;
         if (!(t < 0.0F)) {
            double a = h * Math.PI * 2.0 + t * (1.2F + h2);
            float r = (0.35F + 0.7F * h2) * S * (1.0F + 0.4F * t);
            float y = (0.1F + 0.8F * h) * H * S + t * (0.9F + 1.4F * h2) * S;
            float life = 1.0F - FxPrims.smooth(0.6F, 1.25F, t + delay * 0.5F);
            FxPrims.mixColor(c1, c2, h2);
            FxPrims.whiten(0.45F);
            FxPrims.bill(
               bx + (float)Math.cos(a) * r,
               by + y,
               bz + (float)Math.sin(a) * r,
               (0.07F + 0.06F * h) * S,
               op * life * (0.6F + 0.4F * (float)Math.sin(t * 18.0F + i)),
               4,
               h
            );
         }
      }
   }

   private static void ground(float y, float r, float alpha, int part, float k) {
      FxPrims.plane(bx, by + y, bz, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, r, r, alpha, part, k);
   }

   private static void shockwave(float age, float n, float seed, float op) {
      float e = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, n * 1.3F), 3.0);
      FxPrims.color(c1);
      FxPrims.whiten(0.15F);
      ground(0.03F, (0.4F + 3.6F * e) * S, op * 0.7F * (1.0F - FxPrims.smooth(0.35F, 1.0F, n)), 1, 0.35F + 0.65F * n);
      FxPrims.color(c2);
      float e2 = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, Math.max(0.0F, n - 0.08F) * 1.5F), 3.0);
      ground(0.05F, (0.3F + 2.4F * e2) * S, op * 0.55F * (1.0F - FxPrims.smooth(0.25F, 0.9F, n)), 1, Math.min(1.0F, 0.4F + n * 1.2F));
      FxPrims.color(c1);
      FxPrims.whiten(0.4F);
      FxPrims.bill(bx, by + H * 0.55F * S, bz, (0.6F + 1.9F * e) * S, op * (1.0F - FxPrims.smooth(0.1F, 0.7F, n)), 1, n);
      FxPrims.color(c2);
      FxPrims.whiten(0.7F);
      FxPrims.bill(bx, by + H * 0.55F * S, bz, 1.4F * S, op * (1.0F - FxPrims.smooth(0.0F, 0.3F, n)), 0, 0.0F);
      int N = 18;

      for (int i = 0; i < N; i++) {
         float a = (float)(i * Math.PI * 2.0 / N) + FxPrims.hash(seed + i) * 0.4F;
         float sp = (3.2F + 2.0F * FxPrims.hash(seed * 1.9F + i)) * S;
         float r1 = 0.3F * S + sp * age * (1.0F - 0.35F * n);
         float r0 = Math.max(0.2F * S, r1 - 0.5F * S * (1.0F - n));
         float lift = 0.15F + 0.9F * FxPrims.hash(seed + i * 2.2F) * age - 2.2F * age * age;
         FxPrims.mixColor(c1, c2, FxPrims.hash(seed + i * 3.3F));
         FxPrims.whiten(0.35F);
         float ca = (float)Math.cos(a);
         float sa = (float)Math.sin(a);
         FxPrims.line(
            bx + ca * r0,
            by + Math.max(0.05F, lift * 0.6F),
            bz + sa * r0,
            bx + ca * r1,
            by + Math.max(0.05F, lift),
            bz + sa * r1,
            0.06F * S,
            op * (1.0F - FxPrims.smooth(0.5F, 1.0F, n)),
            7,
            0.0F
         );
      }
   }

   private static void helix(float phase, float turns, float r, float y0, float y1, float head, float len, float w, float alpha, float[] ca, float[] cb) {
      int N = 34;
      float t0 = Math.max(0.0F, head - len);
      if (!(head <= t0)) {
         float px = 0.0F;
         float py = 0.0F;
         float pz = 0.0F;

         for (int i = 0; i <= N; i++) {
            float t = t0 + (head - t0) * i / N;
            double a = phase + t * turns * Math.PI * 2.0;
            float rr = r * (1.0F - 0.35F * t);
            float x = bx + (float)Math.cos(a) * rr;
            float yy = by + y0 + (y1 - y0) * t;
            float z = bz + (float)Math.sin(a) * rr;
            if (i > 0) {
               float u = (float)i / N;
               FxPrims.mixColor(ca, cb, t);
               float ww = w * (0.25F + 0.75F * u);
               FxPrims.taper(px, py, pz, x, yy, z, ww * 0.8F, ww, u - 1.0F / N, u, alpha, 3, u);
            }

            px = x;
            py = yy;
            pz = z;
         }

         FxPrims.color(cb);
         FxPrims.whiten(0.5F);
         FxPrims.bill(px, py, pz, w * 1.8F, alpha, 0, 0.0F);
      }
   }

   private static void supernova(float age, float n, float seed, float op) {
      float cy = by + H * 0.55F * S;
      float flash = 1.0F - FxPrims.smooth(0.0F, 0.45F, n);
      FxPrims.color(c2);
      FxPrims.whiten(0.85F);
      FxPrims.bill(bx, cy, bz, (0.6F + 2.2F * FxPrims.smooth(0.0F, 0.25F, n)) * S, op * flash, 0, 0.0F);
      FxPrims.color(c1);
      FxPrims.whiten(0.3F);
      FxPrims.bill(bx, cy, bz, (1.0F + 1.6F * FxPrims.smooth(0.0F, 0.6F, n)) * S, op * (1.0F - FxPrims.smooth(0.2F, 0.85F, n)) * 0.7F, 0, 0.0F);
      int N = 14;

      for (int i = 0; i < N; i++) {
         float a = (float)(i * Math.PI * 2.0 / N) + (FxPrims.hash(seed + i) - 0.5F) * 0.3F;
         float L = (1.2F + 1.3F * FxPrims.hash(seed * 1.3F + i)) * S * FxPrims.smooth(0.0F, 0.3F, n);
         float r0 = 0.25F * S;
         float ca = (float)Math.cos(a);
         float sa = (float)Math.sin(a);
         FxPrims.mixColor(c1, c2, FxPrims.hash(seed + i * 2.7F));
         FxPrims.whiten(0.5F);
         FxPrims.taper(
            bx + FxPrims.R[0] * ca * r0 + FxPrims.U[0] * sa * r0,
            cy + FxPrims.R[1] * ca * r0 + FxPrims.U[1] * sa * r0,
            bz + FxPrims.R[2] * ca * r0 + FxPrims.U[2] * sa * r0,
            bx + FxPrims.R[0] * ca * (r0 + L) + FxPrims.U[0] * sa * (r0 + L),
            cy + FxPrims.R[1] * ca * (r0 + L) + FxPrims.U[1] * sa * (r0 + L),
            bz + FxPrims.R[2] * ca * (r0 + L) + FxPrims.U[2] * sa * (r0 + L),
            0.16F * S,
            0.0F,
            0.0F,
            1.0F,
            op * (1.0F - FxPrims.smooth(0.15F, 0.7F, n)),
            7,
            0.0F
         );
      }

      FxPrims.color(c1);
      FxPrims.bill(bx, cy, bz, (0.5F + 2.6F * FxPrims.smooth(0.0F, 0.8F, n)) * S, op * (1.0F - n), 1, n);
      FxPrims.color(c2);
      ground(0.03F, (0.4F + 2.2F * FxPrims.smooth(0.0F, 0.8F, n)) * S, op * (1.0F - FxPrims.smooth(0.3F, 1.0F, n)), 1, n);
      sparks(age * 1.4F, n, seed, 18, op * (1.0F - FxPrims.smooth(0.5F, 1.0F, n)));
   }

   private static void pillar(float r0, float r1, float y0, float y1, float alpha, float k) {
      int N = 28;

      for (int i = 0; i < N; i++) {
         double a0 = i * Math.PI * 2.0 / N;
         double a1 = (i + 1) * Math.PI * 2.0 / N;
         float x0 = (float)Math.cos(a0);
         float z0 = (float)Math.sin(a0);
         float x1 = (float)Math.cos(a1);
         float z1 = (float)Math.sin(a1);
         float u0 = (float)i / N;
         float u1 = (float)(i + 1) / N;
         FxPrims.tri(
            bx + x0 * r0,
            by + y0,
            bz + z0 * r0,
            u0,
            0.0F,
            bx + x1 * r0,
            by + y0,
            bz + z1 * r0,
            u1,
            0.0F,
            bx + x1 * r1,
            by + y1,
            bz + z1 * r1,
            u1,
            1.0F,
            alpha,
            2,
            k
         );
         FxPrims.tri(
            bx + x0 * r0,
            by + y0,
            bz + z0 * r0,
            u0,
            0.0F,
            bx + x1 * r1,
            by + y1,
            bz + z1 * r1,
            u1,
            1.0F,
            bx + x0 * r1,
            by + y1,
            bz + z0 * r1,
            u0,
            1.0F,
            alpha,
            2,
            k
         );
      }
   }

   private static void ascension(float age, float n, float seed, float op) {
      float in = FxPrims.smooth(0.0F, 0.12F, n);
      float out = 1.0F - FxPrims.smooth(0.55F, 1.0F, n);
      FxPrims.color(c1);
      FxPrims.whiten(0.35F);
      pillar(0.55F * S, 0.3F * S, 0.0F, (H + 1.6F) * S * (0.4F + 0.6F * in), op * 0.5F * in * out, n);

      for (int i = 0; i < 3; i++) {
         float ph = (float)(i * Math.PI * 2.0 / 3.0) + seed;
         float head = FxPrims.smooth(0.0F, 0.75F, n - i * 0.04F);
         helix(ph, 1.35F, 0.75F * S, 0.05F, (H + 0.9F) * S, head, 0.55F, 0.22F * S, op * out, c2, c1);
      }

      FxPrims.color(c1);
      FxPrims.whiten(0.2F);
      ground(0.02F, (0.5F + 1.6F * FxPrims.smooth(0.0F, 0.6F, n)) * S, op * (1.0F - FxPrims.smooth(0.2F, 0.9F, n)), 1, n);
      sparks(age, n, seed, 22, op * out);
      FxPrims.color(c2);
      FxPrims.whiten(0.6F);
      FxPrims.bill(bx, by + H * 0.6F * S, bz, (0.9F + 0.6F * in) * S, op * (1.0F - FxPrims.smooth(0.0F, 0.35F, n)) * 0.9F, 0, 0.0F);
   }

   private static void runes(float age, float n, float seed, float op) {
      float in = FxPrims.smooth(0.0F, 0.15F, n);
      float out = 1.0F - FxPrims.smooth(0.7F, 1.0F, n);
      FxPrims.color(c1);
      ground(0.025F, (1.15F + 0.15F * in) * S, op * in * out, 5, age);

      for (int i = 0; i < 3; i++) {
         float d = 0.12F + i * 0.14F;
         float t = FxPrims.smooth(d, d + 0.45F, n);
         if (!(t <= 0.0F)) {
            float y = (0.1F + t * (H + 0.2F)) * S;
            FxPrims.mixColor(c1, c2, i / 2.0F);
            FxPrims.plane(
               bx,
               by + y,
               bz,
               1.0F,
               0.0F,
               0.0F,
               0.0F,
               0.0F,
               1.0F,
               (0.85F - 0.18F * i) * S * (1.0F - 0.3F * t),
               (0.85F - 0.18F * i) * S * (1.0F - 0.3F * t),
               op * (1.0F - FxPrims.smooth(0.6F, 1.0F, t)) * out,
               5,
               -age * (1.5F + i)
            );
         }
      }

      FxPrims.color(c2);
      FxPrims.whiten(0.3F);
      pillar(0.62F * S, 0.62F * S, 0.0F, 0.5F * S, op * 0.55F * in * out, 0.5F);
      sparks(age, n, seed, 16, op * out);
   }

   private static void spiral(float age, float n, float seed, float op) {
      float out = 1.0F - FxPrims.smooth(0.75F, 1.0F, n);
      int N = 26;

      for (int s = 0; s < 2; s++) {
         for (int i = 0; i < N; i++) {
            float t = age * 0.9F - i * 0.045F;
            if (!(t < 0.0F)) {
               float hgt = t * (H + 0.8F) * S * 0.75F;
               if (!(hgt > (H + 1.4F) * S)) {
                  double a = seed + s * Math.PI + t * 7.0;
                  float r = (0.62F - 0.18F * Math.min(1.0F, t)) * S;
                  float fade = (1.0F - FxPrims.smooth((H + 0.6F) * S, (H + 1.4F) * S, hgt)) * (1.0F - (float)i / N);
                  FxPrims.mixColor(s == 0 ? c1 : c2, s == 0 ? c2 : c1, (float)i / N);
                  FxPrims.whiten(0.35F * (1.0F - (float)i / N));
                  FxPrims.bill(
                     bx + (float)Math.cos(a) * r,
                     by + 0.1F * S + hgt,
                     bz + (float)Math.sin(a) * r,
                     (0.16F - 0.004F * i) * S,
                     op * fade * out,
                     i == 0 ? 0 : 4,
                     0.3F
                  );
               }
            }
         }
      }

      FxPrims.color(c1);
      FxPrims.whiten(0.2F);
      ground(0.02F, (0.75F + 0.25F * (float)Math.sin(age * 6.0F)) * S, op * 0.8F * (1.0F - FxPrims.smooth(0.3F, 0.9F, n)), 1, 0.35F);
      FxPrims.color(c2);
      FxPrims.whiten(0.5F);
      FxPrims.bill(bx, by + H * 0.5F * S, bz, 1.0F * S, op * 0.5F * (1.0F - FxPrims.smooth(0.0F, 0.3F, n)), 0, 0.0F);
   }
}
