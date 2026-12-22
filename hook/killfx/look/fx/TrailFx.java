package hook.killfx.look.fx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class TrailFx {
   public static final String[] STYLES = new String[]{"Smoke Path", "Wind Gusts", "Ember Path", "Frost Path", "Stardust", "Spirit Wisps", "Glow Footprints"};
   static final int SMOKE = 0;
   static final int GUST = 1;
   static final int FLAME = 2;
   static final int EMBER = 3;
   static final int FROST = 4;
   static final int STAR = 5;
   static final int WISP = 6;
   static final int PRINT = 7;
   public final List<TrailFx.P> particles = new ArrayList<>();
   private int cap = 2400;
   static final int PRINT_SCORCH = 8;

   public void clear() {
      this.particles.clear();
   }

   static double hash(double p) {
      double x = Math.sin(p * 127.1 + 0.3) * 43758.5453;
      return x - Math.floor(x);
   }

   private void add(TrailFx.P p) {
      this.particles.add(p);
      if (this.particles.size() > this.cap) {
         this.particles.subList(0, this.particles.size() - this.cap).clear();
      }
   }

   private static void segment(TrailFx.Sink sink, double[] a, double[] b, double w, float[] R, float[] U, TrailFx.P p, double alpha, float ks, float age) {
      if (!(alpha <= 0.002)) {
         double dx = b[0] - a[0];
         double dy = b[1] - a[1];
         double dz = b[2] - a[2];
         double sx = dx * R[0] + dy * R[1] + dz * R[2];
         double sy = dx * U[0] + dy * U[1] + dz * U[2];
         double l = Math.sqrt(sx * sx + sy * sy);
         if (!(l < 1.0E-6)) {
            double nx = -sy / l;
            double ny = sx / l;
            double ox = (R[0] * nx + U[0] * ny) * w;
            double oy = (R[1] * nx + U[1] * ny) * w;
            double oz = (R[2] * nx + U[2] * ny) * w;
            double[][] q = new double[][]{
               {a[0] - ox, a[1] - oy, a[2] - oz}, {b[0] - ox, b[1] - oy, b[2] - oz}, {b[0] + ox, b[1] + oy, b[2] + oz}, {a[0] + ox, a[1] + oy, a[2] + oz}
            };
            double[][] uv = new double[][]{{0.0, -1.0}, {1.0, -1.0}, {1.0, 1.0}, {0.0, 1.0}};
            sink.quad(q, uv, p.r, p.g, p.b, (float)alpha, ks, age);
         }
      }
   }

   private static float[] mix(float[] a, float[] b, double t) {
      return new float[]{(float)(a[0] + (b[0] - a[0]) * t), (float)(a[1] + (b[1] - a[1]) * t), (float)(a[2] + (b[2] - a[2]) * t)};
   }

   public void move(
      TrailFx.Emitter e, TrailFx.Params p, double now, double x, double y, double z, double height, boolean onGround, float[] color, float[] color2
   ) {
      if (Double.isNaN(e.lx)) {
         e.lx = x;
         e.ly = y;
         e.lz = z;
      } else {
         double dx = x - e.lx;
         double dy = y - e.ly;
         double dz = z - e.lz;
         double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (dist > 8.0) {
            e.lx = x;
            e.ly = y;
            e.lz = z;
         } else {
            double hx = dist > 1.0E-4 ? dx / dist : 0.0;
            double hz = dist > 1.0E-4 ? dz / dist : 0.0;
            double yaw = Math.atan2(hz, hx);

            double spacing = switch (p.style) {
               case 0 -> 0.3;
               case 1 -> 0.55;
               case 2 -> 0.22;
               case 3 -> 0.3;
               case 4 -> 0.16;
               case 5 -> 0.12;
               default -> 0.9;
            } / Math.max(0.15, p.density);
            if (p.style == 6) {
               spacing = 0.85;
            }

            e.carry += dist;

            for (int n = 0; e.carry >= spacing && n < 64; n++) {
               e.carry -= spacing;
               double f = dist > 1.0E-6 ? 1.0 - e.carry / dist : 1.0;
               f = Math.max(0.0, Math.min(1.0, f));
               double px = e.lx + dx * f;
               double py = e.ly + dy * f;
               double pz = e.lz + dz * f;
               this.spawn(e, p, now, px, py, pz, hx, hz, yaw, height, onGround, color, color2);
            }

            if (p.style == 5) {
               double rate = 22.0 * Math.max(0.2, p.density);
               e.stepCarry += rate * 0.05;

               while (e.stepCarry >= 1.0) {
                  e.stepCarry--;
                  int w = e.seq++ % 3;
                  double ang = now * 2.3 + w * 2.0944;
                  double r = 0.75 * p.size;
                  double wy = y + height * (0.35 + 0.25 * Math.sin(now * 1.7 + w * 2.1));
                  this.add(
                     new TrailFx.P(
                        6,
                        x + Math.cos(ang) * r,
                        wy,
                        z + Math.sin(ang) * r,
                        0.0,
                        0.05,
                        0.0,
                        now,
                        0.9 * p.linger,
                        0.16 * p.size,
                        hash(e.seq * 1.37),
                        0.0,
                        w == 1 ? color2 : color
                     )
                  );
               }
            }

            e.lx = x;
            e.ly = y;
            e.lz = z;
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

      return -1;
   }

   public void emit(TrailFx.Sink sink, double now, double[] cam, float[] right, float[] up, double opacity, double wind, double speed) {
      for (TrailFx.P p : this.particles) {
         double a = now - p.t0;
         if (!(a < 0.0) && !(a > p.life)) {
            double k = a / p.life;
            double x = p.x - cam[0];
            double y = p.y - cam[1];
            double z = p.z - cam[2];
            float ks = (float)(p.kind + p.seed * 0.999);
            switch (p.kind) {
               case 0: {
                  double drag = (1.0 - Math.exp(-a * 0.9)) / 0.9;
                  double wx = Math.sin(now * 0.25 + p.seed * 6.0) * 0.35 * wind;
                  double wz = Math.cos(now * 0.21 + p.seed * 4.0) * 0.35 * wind;
                  double cx = x + p.vx * drag + wx * a * 0.4 + Math.sin(a * 1.3 + p.seed * 9.0) * 0.12 * a;
                  double cy = y + p.vy * drag * 2.2 + 0.05 * a * a;
                  double cz = z + p.vz * drag + wz * a * 0.4 + Math.cos(a * 1.1 + p.seed * 7.0) * 0.12 * a;
                  double sz = p.size * (1.0 + 3.2 * (1.0 - Math.exp(-a * 0.9)));
                  double alpha = opacity * 0.42 * smooth(0.0, 0.25, a) * (1.0 - smooth(0.45, 1.0, k));
                  billboard(sink, cx, cy, cz, sz, sz, p.yaw + a * 0.25 * (p.seed - 0.5), right, up, p, alpha, ks, k);
                  break;
               }
               case 1:
                  int seg = 12;
                  double len = 2.6 * p.size;
                  double head = Math.min(1.0, a / p.life * 1.25) * 1.0;
                  double tail = Math.max(0.0, head - 0.42);
                  double curl = 1.2 + 1.6 * p.seed;
                  double[] prev = null;
                  double w = 0.035 * (0.6 + 0.8 * p.seed) * Math.max(0.5, p.size);

                  for (int i = 0; i <= seg; i++) {
                     double s = tail + (head - tail) * i / seg;
                     double[] q = gust(p, s, len, curl, x, y, z, speed * a);
                     if (prev != null) {
                        double edge = (double)i / seg;
                        double fade = Math.sin(Math.PI * edge) * (1.0 - smooth(0.7, 1.0, k)) * smooth(0.0, 0.1, a);
                        segment(sink, prev, q, w * (0.4 + 0.6 * edge), right, up, p, opacity * 0.85 * fade, ks, (float)edge);
                     }

                     prev = q;
                  }
                  break;
               case 2:
                  double grow = smooth(0.0, 0.15, a) * (1.0 - smooth(0.55, 1.0, k));
                  double h = p.size * (2.2 + 0.6 * Math.sin(now * 9.0 + p.seed * 20.0)) * grow;
                  upright(sink, x, y, z, p.size * 0.9 * grow, h, right, p, opacity, ks, k);
                  ground(sink, x, y + 0.002, z, p.size * 2.2, p.yaw, p, opacity * 0.6 * (1.0 - smooth(0.5, 1.0, k)), 8.0F + (float)p.seed * 0.999F, (float)k);
                  break;
               case 3: {
                  double cx = x + p.vx * a + Math.sin(a * 5.0 + p.seed * 30.0) * 0.08 * a;
                  double cy = y + p.vy * a * (1.0 - 0.25 * a);
                  double cz = z + p.vz * a + Math.cos(a * 4.0 + p.seed * 20.0) * 0.08 * a;
                  double sz = p.size * (1.0 - smooth(0.6, 1.0, k));
                  billboard(sink, cx, cy, cz, sz, sz, 0.0, right, up, p, opacity * (1.0 - smooth(0.5, 1.0, k)), ks, k);
                  break;
               }
               case 4: {
                  double sz = p.size * (0.35 + 0.65 * smooth(0.0, 0.6, a));
                  ground(sink, x, y, z, sz * 2.0, p.yaw, p, opacity * (1.0 - smooth(0.75, 1.0, k)), ks, (float)k);
                  break;
               }
               case 5: {
                  double cx = x + p.vx * a;
                  double cy = y + p.vy * a;
                  double cz = z + p.vz * a;
                  double tw = 0.6 + 0.4 * Math.sin(now * (8.0 + 6.0 * p.seed) + p.seed * 40.0);
                  double sz = p.size * (0.6 + 0.6 * tw) * (1.0 - smooth(0.7, 1.0, k));
                  billboard(sink, cx, cy, cz, sz, sz, now * 0.6 + p.seed * 3.0, right, up, p, opacity * tw * smooth(0.0, 0.08, a), ks, k);
                  break;
               }
               case 6: {
                  double sz = p.size * (1.0 - k);
                  billboard(sink, x, y + p.vy * a, z, sz, sz, 0.0, right, up, p, opacity * (1.0 - k) * smooth(0.0, 0.05, a), ks, k);
                  break;
               }
               default:
                  ground(sink, x, y, z, p.size * 1.7, p.yaw, p, opacity * smooth(0.0, 0.1, a) * (1.0 - smooth(0.6, 1.0, k)), ks, (float)k);
            }
         }
      }
   }

   public static TrailFx.Sink worldSink(VertexSink out) {
      return (q, uv, r, g, b, a, ks, age) -> {
         int[] order = new int[]{0, 1, 2, 0, 2, 3};

         for (int i : order) {
            out.v((float)q[i][0], (float)q[i][1], (float)q[i][2], (float)uv[i][0], (float)uv[i][1], r, g, b, a, ks, age);
         }
      };
   }

   private static void upright(TrailFx.Sink sink, double x, double y, double z, double hw, double h, float[] R, TrailFx.P p, double alpha, float ks, double age) {
      if (!(alpha <= 0.002) && !(h <= 0.001)) {
         double rx = R[0];
         double rz = R[2];
         double rl = Math.sqrt(rx * rx + rz * rz);
         if (rl < 1.0E-4) {
            rx = 1.0;
            rz = 0.0;
         } else {
            rx /= rl;
            rz /= rl;
         }

         double[][] uv = new double[][]{{-1.0, 0.0}, {1.0, 0.0}, {1.0, 1.0}, {-1.0, 1.0}};
         double[][] q = new double[][]{
            {x - rx * hw, y, z - rz * hw}, {x + rx * hw, y, z + rz * hw}, {x + rx * hw, y + h, z + rz * hw}, {x - rx * hw, y + h, z - rz * hw}
         };
         sink.quad(q, uv, p.r, p.g, p.b, (float)alpha, ks, (float)age);
      }
   }

   private static void billboard(
      TrailFx.Sink sink,
      double cx,
      double cy,
      double cz,
      double hw,
      double hh,
      double rot,
      float[] R,
      float[] U,
      TrailFx.P p,
      double alpha,
      float ks,
      double age
   ) {
      if (!(alpha <= 0.002)) {
         double c = Math.cos(rot);
         double s = Math.sin(rot);
         double[][] uv = new double[][]{{-1.0, -1.0}, {1.0, -1.0}, {1.0, 1.0}, {-1.0, 1.0}};
         double[][] q = new double[4][];

         for (int i = 0; i < 4; i++) {
            double lx = (uv[i][0] * c - uv[i][1] * s) * hw;
            double ly = (uv[i][0] * s + uv[i][1] * c) * hh;
            q[i] = new double[]{cx + R[0] * lx + U[0] * ly, cy + R[1] * lx + U[1] * ly, cz + R[2] * lx + U[2] * ly};
         }

         sink.quad(q, uv, p.r, p.g, p.b, (float)alpha, ks, (float)age);
      }
   }

   private static void ground(TrailFx.Sink sink, double x, double y, double z, double size, double yaw, TrailFx.P p, double alpha, float ks, float age) {
      if (!(alpha <= 0.002)) {
         double h = size * 0.5;
         double c = Math.cos(yaw);
         double s = Math.sin(yaw);
         double[][] uv = new double[][]{{-1.0, -1.0}, {1.0, -1.0}, {1.0, 1.0}, {-1.0, 1.0}};
         double[][] q = new double[4][];

         for (int i = 0; i < 4; i++) {
            double lx = uv[i][0] * h;
            double lz = uv[i][1] * h;
            q[i] = new double[]{x + lx * c - lz * s, y, z + lx * s + lz * c};
         }

         sink.quad(q, uv, p.r, p.g, p.b, (float)alpha, ks, age);
      }
   }

   public void setCap(int cap) {
      this.cap = Math.max(100, cap);
   }

   private void spawn(
      TrailFx.Emitter e,
      TrailFx.Params p,
      double now,
      double x,
      double y,
      double z,
      double hx,
      double hz,
      double yaw,
      double height,
      boolean onGround,
      float[] c,
      float[] c2
   ) {
      double s = hash(e.seq++ * 0.7131 + x * 3.1 + z * 1.7);
      double s2 = hash(s * 91.7 + 3.0);
      double s3 = hash(s * 47.3 + 9.0);
      double sideX = -hz;
      double sideZ = hx;
      switch (p.style) {
         case 0:
            double off = (s - 0.5) * 0.5;
            this.add(
               new TrailFx.P(
                  0,
                  x + sideX * off,
                  y + 0.15 + s2 * 0.35,
                  z + sideZ * off,
                  (s3 - 0.5) * 0.12 - hx * 0.15,
                  0.18 + 0.12 * s2,
                  (s - 0.5) * 0.12 - hz * 0.15,
                  now,
                  3.4 * p.linger * (0.8 + 0.4 * s3),
                  (0.32 + 0.18 * s) * p.size,
                  s,
                  s2 * 6.28,
                  mix(c, c2, s2 * 0.6)
               )
            );
            break;
         case 1: {
            double ang = s * Math.PI * 2.0;
            double r = (0.45 + 0.5 * s2) * p.size;
            double gy = y + height * (0.1 + 0.85 * s3);
            this.add(
               new TrailFx.P(
                  1, x + Math.cos(ang) * r * 0.6, gy, z + Math.sin(ang) * r * 0.6, -hx, (s2 - 0.5) * 0.25, -hz, now, 0.85 * p.linger, r, s, yaw, mix(c, c2, s3)
               )
            );
            break;
         }
         case 2:
            if (onGround) {
               double offx = (s - 0.5) * 0.35;
               this.add(
                  new TrailFx.P(
                     2,
                     x + sideX * offx,
                     y + 0.02,
                     z + sideZ * offx,
                     0.0,
                     0.0,
                     0.0,
                     now,
                     1.5 * p.linger * (0.7 + 0.5 * s2),
                     (0.22 + 0.16 * s3) * p.size,
                     s,
                     0.0,
                     c
                  )
               );

               for (int i = 0; i < 2; i++) {
                  double q = hash(s * 13.0 + i * 5.1);
                  this.add(
                     new TrailFx.P(
                        3,
                        x + sideX * offx + (q - 0.5) * 0.3,
                        y + 0.1,
                        z + sideZ * offx + (hash(q * 7.0) - 0.5) * 0.3,
                        (q - 0.5) * 0.25,
                        0.7 + 0.8 * q,
                        (hash(q * 3.0) - 0.5) * 0.25,
                        now,
                        1.2 * p.linger,
                        0.045 * p.size,
                        q,
                        0.0,
                        c2
                     )
                  );
               }
            }
            break;
         case 3:
            if (onGround) {
               double offx = (s - 0.5) * 0.7;
               this.add(
                  new TrailFx.P(
                     4,
                     x + sideX * offx,
                     y + 0.015 + s * 0.004,
                     z + sideZ * offx,
                     0.0,
                     0.0,
                     0.0,
                     now,
                     4.5 * p.linger,
                     (0.35 + 0.35 * s2) * p.size,
                     s,
                     s3 * 6.28,
                     mix(c, c2, s3 * 0.5)
                  )
               );
               if (s2 > 0.6) {
                  this.add(
                     new TrailFx.P(5, x + sideX * offx, y + 0.1 + s3 * 0.5, z + sideZ * offx, 0.0, 0.05, 0.0, now, 1.0 * p.linger, 0.08 * p.size, s2, 0.0, c2)
                  );
               }
            }
            break;
         case 4: {
            double ang = s * Math.PI * 2.0;
            double r = 0.35 * s2 * p.size;
            this.add(
               new TrailFx.P(
                  5,
                  x + Math.cos(ang) * r,
                  y + height * (0.15 + 0.7 * s3),
                  z + Math.sin(ang) * r,
                  (s - 0.5) * 0.1,
                  -0.08 - 0.1 * s2,
                  (s3 - 0.5) * 0.1,
                  now,
                  2.6 * p.linger * (0.6 + 0.6 * s2),
                  (0.07 + 0.08 * s3) * p.size,
                  s,
                  0.0,
                  mix(c, c2, s2)
               )
            );
         }
         case 5:
            break;
         default:
            if (onGround) {
               e.leftFoot = !e.leftFoot;
               double offx = (e.leftFoot ? -1 : 1) * 0.14;
               this.add(
                  new TrailFx.P(
                     7,
                     x + sideX * offx,
                     y + 0.015,
                     z + sideZ * offx,
                     0.0,
                     0.0,
                     0.0,
                     now,
                     5.0 * p.linger,
                     0.34 * p.size,
                     e.leftFoot ? 0.25 : 0.75,
                     yaw,
                     e.leftFoot ? c : c2
                  )
               );
            }
      }
   }

   public void prune(double now) {
      Iterator<TrailFx.P> it = this.particles.iterator();

      while (it.hasNext()) {
         TrailFx.P p = it.next();
         if (now - p.t0 > p.life) {
            it.remove();
         }
      }
   }

   static double smooth(double e0, double e1, double x) {
      double t = Math.max(0.0, Math.min(1.0, (x - e0) / (e1 - e0)));
      return t * t * (3.0 - 2.0 * t);
   }

   private static double[] gust(TrailFx.P p, double s, double len, double curl, double x, double y, double z, double travel) {
      double ang = p.yaw + Math.PI;
      double fx = Math.cos(ang);
      double fz = Math.sin(ang);
      double sx = -fz;
      double sz = fx;
      double along = s * len;
      double swirl = Math.sin(s * Math.PI * curl + p.seed * 6.28) * 0.35 * p.size;
      double lift = Math.cos(s * Math.PI * curl * 0.7 + p.seed * 3.1) * 0.18 * p.size + p.vy * s;
      double rad = p.size * 0.15 * s;
      return new double[]{
         x + fx * along + sx * swirl + Math.cos(s * 9.0 + p.seed * 9.0) * rad, y + lift, z + fz * along + sz * swirl + Math.sin(s * 9.0 + p.seed * 9.0) * rad
      };
   }

   public static final class Emitter {
      double lx = Double.NaN;
      double ly;
      double lz;
      double carry = 0.0;
      double stepCarry = 0.0;
      boolean leftFoot = false;
      int seq = 0;
   }

   public static final class P {
      public final int kind;
      public final double x;
      public final double y;
      public final double z;
      public final double vx;
      public final double vy;
      public final double vz;
      public final double t0;
      public final double life;
      public final double size;
      public final double seed;
      public final double yaw;
      public final float r;
      public final float g;
      public final float b;

      P(int kind, double x, double y, double z, double vx, double vy, double vz, double t0, double life, double size, double seed, double yaw, float[] c) {
         this.kind = kind;
         this.x = x;
         this.y = y;
         this.z = z;
         this.vx = vx;
         this.vy = vy;
         this.vz = vz;
         this.t0 = t0;
         this.life = life;
         this.size = size;
         this.seed = seed;
         this.yaw = yaw;
         this.r = c[0];
         this.g = c[1];
         this.b = c[2];
      }
   }

   public record Params(int style, double density, double linger, double size, double wind, double speed) {
   }

   public interface Sink {
      void quad(double[][] var1, double[][] var2, float var3, float var4, float var5, float var6, float var7, float var8);
   }
}
