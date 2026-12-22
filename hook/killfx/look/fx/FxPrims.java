package hook.killfx.look.fx;

final class FxPrims {
   static VertexSink sink;
   static float[] R = new float[]{1.0F, 0.0F, 0.0F};
   static float[] U = new float[]{0.0F, 1.0F, 0.0F};
   static float cR = 1.0F;
   static float cG = 1.0F;
   static float cB = 1.0F;

   static void plane(float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, float ha, float hb, float alpha, int part, float k) {
      float ax1 = ax * ha;
      float ay1 = ay * ha;
      float az1 = az * ha;
      float bx1 = bx * hb;
      float by1 = by * hb;
      float bz1 = bz * hb;
      tri(
         x - ax1 - bx1,
         y - ay1 - by1,
         z - az1 - bz1,
         -1.0F,
         -1.0F,
         x + ax1 - bx1,
         y + ay1 - by1,
         z + az1 - bz1,
         1.0F,
         -1.0F,
         x + ax1 + bx1,
         y + ay1 + by1,
         z + az1 + bz1,
         1.0F,
         1.0F,
         alpha,
         part,
         k
      );
      tri(
         x - ax1 - bx1,
         y - ay1 - by1,
         z - az1 - bz1,
         -1.0F,
         -1.0F,
         x + ax1 + bx1,
         y + ay1 + by1,
         z + az1 + bz1,
         1.0F,
         1.0F,
         x - ax1 + bx1,
         y - ay1 + by1,
         z - az1 + bz1,
         -1.0F,
         1.0F,
         alpha,
         part,
         k
      );
   }

   private FxPrims() {
   }

   static float hash(float p) {
      double x = Math.sin(p * 127.1 + 311.7) * 43758.5453;
      return (float)(x - Math.floor(x));
   }

   static void line(float ax, float ay, float az, float bx, float by, float bz, float width, float alpha, int part, float k) {
      float dx = bx - ax;
      float dy = by - ay;
      float dz = bz - az;
      float mx = (ax + bx) * 0.5F;
      float my = (ay + by) * 0.5F;
      float mz = (az + bz) * 0.5F;
      float sx = dy * mz - dz * my;
      float sy = dz * mx - dx * mz;
      float sz = dx * my - dy * mx;
      float l = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (!(l < 1.0E-7F)) {
         float hw = width * 0.5F / l;
         sx *= hw;
         sy *= hw;
         sz *= hw;
         tri(ax - sx, ay - sy, az - sz, 0.0F, -1.0F, bx - sx, by - sy, bz - sz, 1.0F, -1.0F, bx + sx, by + sy, bz + sz, 1.0F, 1.0F, alpha, part, k);
         tri(ax - sx, ay - sy, az - sz, 0.0F, -1.0F, bx + sx, by + sy, bz + sz, 1.0F, 1.0F, ax + sx, ay + sy, az + sz, 0.0F, 1.0F, alpha, part, k);
      }
   }

   static void begin(VertexSink out, float[] right, float[] up) {
      sink = out;
      R = right;
      U = up;
   }

   static void color(float[] c) {
      cR = c[0];
      cG = c[1];
      cB = c[2];
   }

   static void color(float r, float g, float b) {
      cR = r;
      cG = g;
      cB = b;
   }

   static void taper(float ax, float ay, float az, float bx, float by, float bz, float wa, float wb, float ua, float ub, float alpha, int part, float k) {
      float dx = bx - ax;
      float dy = by - ay;
      float dz = bz - az;
      float mx = (ax + bx) * 0.5F;
      float my = (ay + by) * 0.5F;
      float mz = (az + bz) * 0.5F;
      float sx = dy * mz - dz * my;
      float sy = dz * mx - dx * mz;
      float sz = dx * my - dy * mx;
      float l = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (!(l < 1.0E-7F)) {
         sx /= l;
         sy /= l;
         sz /= l;
         float ha = wa * 0.5F;
         float hb = wb * 0.5F;
         tri(
            ax - sx * ha,
            ay - sy * ha,
            az - sz * ha,
            ua,
            -1.0F,
            bx - sx * hb,
            by - sy * hb,
            bz - sz * hb,
            ub,
            -1.0F,
            bx + sx * hb,
            by + sy * hb,
            bz + sz * hb,
            ub,
            1.0F,
            alpha,
            part,
            k
         );
         tri(
            ax - sx * ha,
            ay - sy * ha,
            az - sz * ha,
            ua,
            -1.0F,
            bx + sx * hb,
            by + sy * hb,
            bz + sz * hb,
            ub,
            1.0F,
            ax + sx * ha,
            ay + sy * ha,
            az + sz * ha,
            ua,
            1.0F,
            alpha,
            part,
            k
         );
      }
   }

   static void tri(
      float x0,
      float y0,
      float z0,
      float u0,
      float v0,
      float x1,
      float y1,
      float z1,
      float u1,
      float v1,
      float x2,
      float y2,
      float z2,
      float u2,
      float v2,
      float a,
      int part,
      float k
   ) {
      float al = Math.max(0.0F, Math.min(1.0F, a));
      if (!(al <= 0.002F)) {
         sink.v(x0, y0, z0, u0, v0, cR, cG, cB, al, part, k);
         sink.v(x1, y1, z1, u1, v1, cR, cG, cB, al, part, k);
         sink.v(x2, y2, z2, u2, v2, cR, cG, cB, al, part, k);
      }
   }

   static float clamp01(float x) {
      return x < 0.0F ? 0.0F : (x > 1.0F ? 1.0F : x);
   }

   static float smooth(float e0, float e1, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
      return t * t * (3.0F - 2.0F * t);
   }

   static void mixColor(float[] a, float[] b, float t) {
      cR = a[0] + (b[0] - a[0]) * t;
      cG = a[1] + (b[1] - a[1]) * t;
      cB = a[2] + (b[2] - a[2]) * t;
   }

   static void bill(float x, float y, float z, float size, float alpha, int part, float k) {
      plane(x, y, z, R[0], R[1], R[2], U[0], U[1], U[2], size, size, alpha, part, k);
   }

   static void whiten(float k) {
      cR = cR + (1.0F - cR) * k;
      cG = cG + (1.0F - cG) * k;
      cB = cB + (1.0F - cB) * k;
   }

   static void billRot(float x, float y, float z, float size, float ang, float alpha, int part, float k) {
      float c = (float)Math.cos(ang);
      float s = (float)Math.sin(ang);
      float ax = R[0] * c + U[0] * s;
      float ay = R[1] * c + U[1] * s;
      float az = R[2] * c + U[2] * s;
      float bx = -R[0] * s + U[0] * c;
      float by = -R[1] * s + U[1] * c;
      float bz = -R[2] * s + U[2] * c;
      plane(x, y, z, ax, ay, az, bx, by, bz, size, size, alpha, part, k);
   }

   static float fract(float v) {
      return v - (float)Math.floor(v);
   }
}
