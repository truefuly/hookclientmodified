package hook.killfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.InflaterInputStream;
import javax.imageio.ImageIO;
import net.minecraft.class_1011;

/**
 * A detailed 3D model of the kill animations (car, rocket, piñata ...). It is read once in the background, stays on the
 * graphics card and costs next to nothing to draw again. Made with the Blender scripts in the private folder.
 */
final class Model {
    static final int SOLID = 0, GLASS = 1, STRIDE = 32;

    /** A piece that can move on its own; its corners are relative to its pivot. */
    static final class Part {
        final Model model;
        final String name;
        final int kind, first, count;
        /** Smallest corner and size. */
        final float[] low, size;

        private Part(Model model, String name, int kind, int first, int count, float[] low, float[] size) {
            this.model = model;
            this.name = name;
            this.kind = kind;
            this.first = first;
            this.count = count;
            this.low = low;
            this.size = size;
        }
    }

    final String name;
    private final boolean pictures;
    final Map<String, Part> parts = new LinkedHashMap<>();
    private ByteBuffer vertexData, indexData;
    GpuBuffer vertices, indices;
    /** Colour, bumps and surface (shade, roughness, metal); empty = plain colours. */
    final GpuTextureView[] maps = new GpuTextureView[3];
    private final List<List<ByteBuffer>> levels = new ArrayList<>();
    private final int[] side = new int[3];

    Model(String name, boolean pictures) {
        this.name = name;
        this.pictures = pictures;
    }

    Part part(String name) {
        Part p = parts.get(name);
        if (p == null) throw new IllegalArgumentException("no part " + name + " in " + this.name);
        return p;
    }

    boolean textured() {
        return pictures;
    }

    // ------------------------------------------------------------------ reading (background)

    private byte[] b;
    private int at;

    private int u8() {
        return b[at++] & 255;
    }

    private int u16() {
        return u8() << 8 | u8();
    }

    private int i32() {
        return u16() << 16 | u16();
    }

    private float f32() {
        return Float.intBitsToFloat(i32());
    }

    void read() throws IOException {
        try (InputStream in = new InflaterInputStream(open(name + ".hkm"))) {
            b = in.readAllBytes();
        }
        at = 0;
        if (i32() != 0x484B4D31) throw new IOException(name + " is not a model");
        int n = u16(), allV = 0, allI = 0;
        int[] nv = new int[n], ni = new int[n], from = new int[n];
        float[][] low = new float[n][3], size = new float[n][3], uv = new float[n][4];
        for (int i = 0; i < n; i++) {
            int l = u8();
            String part = new String(b, at, l, java.nio.charset.StandardCharsets.UTF_8);
            at += l;
            int kind = u8();
            for (int k = 0; k < 3; k++) low[i][k] = f32();
            for (int k = 0; k < 3; k++) size[i][k] = f32();
            for (int k = 0; k < 4; k++) uv[i][k] = f32();
            nv[i] = i32();
            ni[i] = i32();
            from[i] = allI;
            parts.put(part, new Part(this, part, kind, allI, ni[i], low[i], size[i]));
            allV += nv[i];
            allI += ni[i];
        }
        ByteBuffer v = ByteBuffer.allocateDirect(allV * STRIDE).order(ByteOrder.nativeOrder()), x = ByteBuffer.allocateDirect(allI * 4).order(ByteOrder.nativeOrder());
        int base = 0;
        for (int i = 0; i < n; i++) {
            // every byte of every field lies in its own row (packs better)
            int c = nv[i], p = at, e = p + c * 6, t = e + c * 4, col = t + c * 4, mat = col + c * 4, ix = mat + c * 4, m = ni[i];
            for (int j = 0; j < c; j++) {
                int o = (base + j) * STRIDE;
                for (int k = 0; k < 3; k++) v.putFloat(o + k * 4, low[i][k] + size[i][k] * word(p, c, k, j) / 65535f);
                for (int k = 0; k < 4; k++) v.put(o + 12 + k, b[col + c * k + j]);
                v.putFloat(o + 16, uv[i][0] + uv[i][2] * word(t, c, 0, j) / 65535f);
                v.putFloat(o + 20, uv[i][1] + uv[i][3] * word(t, c, 1, j) / 65535f);
                v.putShort(o + 24, (short) word(e, c, 0, j));
                v.putShort(o + 26, (short) word(e, c, 1, j));
                for (int k = 0; k < 4; k++) v.put(o + 28 + k, b[mat + c * k + j]);
            }
            int id = 0;
            for (int j = 0; j < m; j++) {
                int z = b[ix + j] & 255 | (b[ix + m + j] & 255) << 8 | (b[ix + 2 * m + j] & 255) << 16 | (b[ix + 3 * m + j] & 255) << 24;
                id += z >>> 1 ^ -(z & 1);
                x.putInt((from[i] + j) * 4, id + base);
            }
            at = ix + m * 4;
            base += c;
        }
        b = null;
        if (pictures) for (int i = 0; i < 3; i++) levels.add(shrink(picture(name + "_" + "cns".charAt(i) + ".jpg"), i));
        indexData = x;
        vertexData = v;
    }

    private int word(int from, int n, int field, int j) {
        return b[from + n * field * 2 + j] & 255 | (b[from + n * (field * 2 + 1) + j] & 255) << 8;
    }

    private static InputStream open(String file) throws IOException {
        InputStream in = Model.class.getResourceAsStream("/assets/hook/killfx/" + file);
        if (in == null) throw new IOException("missing " + file);
        return in;
    }

    private static int[][] picture(String file) throws IOException {
        byte[] raw;
        try (InputStream in = open(file)) {
            raw = in.readAllBytes();
        }
        // kept in memory: ImageIO's own cache would write a file for every picture
        BufferedImage img = ImageIO.read(new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(raw)));
        int w = img.getWidth(), h = img.getHeight();
        return new int[][]{img.getRGB(0, 0, w, h, null, 0, w), {w, h}};
    }

    /** All sizes down to a few pixels, so it does not flicker far away. */
    private List<ByteBuffer> shrink(int[][] pic, int slot) {
        int w = pic[1][0];
        int[] px = pic[0];
        side[slot] = w;
        List<ByteBuffer> out = new ArrayList<>();
        while (true) {
            ByteBuffer o = ByteBuffer.allocateDirect(w * w * 4);
            for (int c : px) o.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) 255);
            out.add(o.flip());
            if (w <= 4) return out;
            int half = w / 2;
            int[] next = new int[half * half];
            for (int y = 0; y < half; y++) for (int x = 0; x < half; x++) {
                int a = px[y * 2 * w + x * 2], b = px[y * 2 * w + x * 2 + 1], c = px[(y * 2 + 1) * w + x * 2], d = px[(y * 2 + 1) * w + x * 2 + 1], v = 0;
                for (int s = 0; s < 24; s += 8) v |= ((a >> s & 255) + (b >> s & 255) + (c >> s & 255) + (d >> s & 255) + 2 >> 2) << s;
                next[y * half + x] = v;
            }
            px = next;
            w = half;
        }
    }

    // ------------------------------------------------------------------ graphics card (render thread)

    private int step;

    boolean uploaded() {
        return vertices != null && (!pictures || step > 3);
    }

    /** One piece of the work; spread over some frames nothing stutters. */
    void upload() {
        var dev = RenderSystem.getDevice();
        if (vertices == null) {
            vertices = dev.createBuffer(() -> "Hook kill " + name, GpuBuffer.USAGE_VERTEX, vertexData);
            indices = dev.createBuffer(() -> "Hook kill " + name + " faces", GpuBuffer.USAGE_INDEX, indexData);
            vertexData = indexData = null;
            step = 1;
            return;
        }
        int i = step - 1, w = side[i];
        List<ByteBuffer> all = levels.get(i);
        GpuTexture t = dev.createTexture(() -> "Hook kill " + name, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, w, w, 1, all.size());
        for (int l = 0; l < all.size(); l++) dev.createCommandEncoder().writeToTexture(t, all.get(l), class_1011.class_1012.field_4997, l, 0, 0, 0, w >> l, w >> l);
        maps[i] = dev.createTextureView(t);
        levels.set(i, null);
        step++;
    }
}
