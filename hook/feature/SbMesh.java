package hook.feature;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import hook.mixin.RenderPipelinesAccessor;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.class_1044;
import net.minecraft.class_1058;
import net.minecraft.class_1059;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_2464;
import net.minecraft.class_2680;
import net.minecraft.class_276;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_5819;
import net.minecraft.class_776;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The textured blocks of one 16x16x16 part of a schematic, kept on the graphics card. Built off the game thread once,
 * after that a frame only costs a draw call per part, however many blocks are in it.
 */
final class SbMesh {
    private static final int STRIDE = class_290.field_1575.getVertexSize();
    /** First the depth of the nearest hologram surface, then only that surface in colour: no blocks shine through each other. */
    private static final RenderPipeline DEPTH = base("schematic_depth").withColorWrite(false).withDepthWrite(true).withCull(true).build();
    private static final RenderPipeline GHOST = base("schematic_ghost").withBlend(BlendFunction.TRANSLUCENT).withDepthWrite(false).withCull(true).build();
    private static final RenderPipeline SOLID = base("schematic_preview").withoutBlend().withDepthWrite(true).withCull(false).build();

    private GpuBuffer buffer;
    int indices;

    private static RenderPipeline.Builder base(String name) {
        return RenderPipeline.builder(new RenderPipeline.Snippet[]{RenderPipelinesAccessor.hook$getTransformsSnippet()}).withLocation(class_2960.method_60655("hook", "pipeline/" + name))
            .withVertexShader("core/position_tex_color").withFragmentShader("core/position_tex_color").withSampler("Sampler0")
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withVertexFormat(class_290.field_1575, VertexFormat.class_5596.field_27382);
    }

    // ------------------------------------------------------------------ building (any thread)

    /** Takes the block models' vertices and keeps position, texture and colour. */
    static final class Builder implements class_4588 {
        private ByteBuffer buf = ByteBuffer.allocateDirect(1 << 16).order(ByteOrder.nativeOrder());
        private float ox, oy, oz;
        private int at = -STRIDE;

        private void vertex(float x, float y, float z) {
            this.at += STRIDE;
            if (this.at + STRIDE > this.buf.capacity()) {
                ByteBuffer n = ByteBuffer.allocateDirect(this.buf.capacity() * 2).order(ByteOrder.nativeOrder());
                this.buf.position(0).limit(this.at);
                n.put(this.buf);
                this.buf = n;
                this.buf.clear();
            }
            this.buf.putFloat(this.at, x + this.ox).putFloat(this.at + 4, y + this.oy).putFloat(this.at + 8, z + this.oz);
            this.buf.putInt(this.at + 20, -1);
        }

        @Override
        public class_4588 method_22912(float x, float y, float z) {
            this.vertex(x, y, z);
            return this;
        }

        @Override
        public class_4588 method_1336(int r, int g, int b, int a) {
            this.buf.put(this.at + 20, (byte) r).put(this.at + 21, (byte) g).put(this.at + 22, (byte) b).put(this.at + 23, (byte) a);
            return this;
        }

        @Override
        public class_4588 method_39415(int argb) {
            return this.method_1336(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
        }

        @Override
        public class_4588 method_22913(float u, float v) {
            this.buf.putFloat(this.at + 12, u).putFloat(this.at + 16, v);
            return this;
        }

        @Override
        public class_4588 method_60796(int u, int v) {
            return this;
        }

        @Override
        public class_4588 method_22921(int u, int v) {
            return this;
        }

        @Override
        public class_4588 method_22914(float x, float y, float z) {
            return this;
        }

        @Override
        public class_4588 method_75298(float w) {
            return this;
        }

        private void corner(double x, double y, double z, float u, float v, int shade) {
            this.vertex((float) x, (float) y, (float) z);
            this.method_22913(u, v).method_1336(shade, shade, shade, 255);
        }

        /** Chests, beds, signs...: they have no block model, so their shape in their particle texture. */
        private void box(class_238 b, class_1058 s) {
            double x1 = b.field_1323, y1 = b.field_1322, z1 = b.field_1321, x2 = b.field_1320, y2 = b.field_1325, z2 = b.field_1324;
            float u1 = s.method_4594(), u2 = s.method_4577(), v1 = s.method_4593(), v2 = s.method_4575();
            this.corner(x1, y2, z1, u1, v1, 255); this.corner(x1, y2, z2, u1, v2, 255); this.corner(x2, y2, z2, u2, v2, 255); this.corner(x2, y2, z1, u2, v1, 255);
            this.corner(x1, y1, z2, u1, v2, 128); this.corner(x1, y1, z1, u1, v1, 128); this.corner(x2, y1, z1, u2, v1, 128); this.corner(x2, y1, z2, u2, v2, 128);
            this.corner(x2, y2, z1, u1, v1, 204); this.corner(x2, y1, z1, u1, v2, 204); this.corner(x1, y1, z1, u2, v2, 204); this.corner(x1, y2, z1, u2, v1, 204);
            this.corner(x1, y2, z2, u1, v1, 204); this.corner(x1, y1, z2, u1, v2, 204); this.corner(x2, y1, z2, u2, v2, 204); this.corner(x2, y2, z2, u2, v1, 204);
            this.corner(x1, y2, z1, u1, v1, 153); this.corner(x1, y1, z1, u1, v2, 153); this.corner(x1, y1, z2, u2, v2, 153); this.corner(x1, y2, z2, u2, v1, 153);
            this.corner(x2, y2, z2, u1, v1, 153); this.corner(x2, y1, z2, u1, v2, 153); this.corner(x2, y1, z1, u2, v2, 153); this.corner(x2, y2, z1, u2, v1, 153);
        }

        ByteBuffer done() {
            this.buf.position(0).limit(this.at + STRIDE);
            return this.buf;
        }
    }

    /** The blocks marked in {@code mask} (bit y*256+z*16+x) of the part starting at schematic cell bx, by, bz. */
    static ByteBuffer build(SbSchematic s, int bx, int by, int bz, long[] mask) {
        Builder out = new Builder();
        class_776 models = class_310.method_1551().method_1541();
        class_4587 pose = new class_4587();
        class_5819 random = class_5819.method_43047();
        class_2338.class_2339 p = new class_2338.class_2339(), q = new class_2338.class_2339();
        for (int i = 0; i < 4096; i++) {
            if ((mask[i >> 6] >>> (i & 63) & 1L) == 0) continue;
            int lx = i & 15, lz = i >> 4 & 15, ly = i >> 8;
            p.method_10103(s.x + bx + lx, s.y + by + ly, s.z + bz + lz);
            class_2680 st = s.method_8320(p);
            boolean hidden = true;
            for (net.minecraft.class_2350 d : net.minecraft.class_2350.values()) {
                q.method_10103(p.method_10263() + d.method_10148(), p.method_10264() + d.method_10164(), p.method_10260() + d.method_10165());
                if (!s.method_8320(q).method_26216() || !s.shows(q.method_10264())) { hidden = false; break; }
            }
            if (hidden) continue;
            try {
                if (!st.method_26227().method_15769()) {
                    // liquids write their place inside the world chunk, not inside our part
                    out.ox = lx - (p.method_10263() & 15);
                    out.oy = ly - (p.method_10264() & 15);
                    out.oz = lz - (p.method_10260() & 15);
                    models.method_3352(p, s, out, st, st.method_26227());
                    out.ox = out.oy = out.oz = 0;
                }
                if (st.method_26217() == class_2464.field_11458) {
                    random.method_43052(st.method_26190(p));
                    pose.method_22903();
                    pose.method_46416(lx, ly, lz);
                    models.method_3355(st, p, s, pose, out, true, models.method_3349(st).method_68512(random));
                    pose.method_22909();
                } else if (st.method_26204() instanceof net.minecraft.class_2343 && st.method_26227().method_15769() || SbWorld.container(st)) {
                    class_1058 icon = models.method_3349(st).method_68511();
                    for (class_238 b : st.method_26218(s, p).method_1090()) out.box(b.method_989(lx, ly, lz), icon);
                }
            } catch (Throwable ignored) {
                out.ox = out.oy = out.oz = 0; // a block another mod draws in its own way: left out of the hologram
            }
        }
        return out.done();
    }

    // ------------------------------------------------------------------ drawing (render thread)

    void upload(ByteBuffer data) {
        this.close();
        int vertices = data.remaining() / STRIDE;
        if (vertices < 4) return;
        this.buffer = RenderSystem.getDevice().createBuffer(() -> "Hook schematic", 32, data);
        this.indices = vertices / 4 * 6;
    }

    void close() {
        if (this.buffer != null) this.buffer.close();
        this.buffer = null;
        this.indices = 0;
    }

    /** Draws parts with the given matrices. {@code projection} null = the world's own. */
    static void draw(List<SbMesh> parts, List<Matrix4f> matrices, float alpha, class_276 target, boolean solid, GpuBufferSlice projection) {
        if (parts.isEmpty()) return;
        int max = 0;
        GpuBufferSlice[] uniforms = new GpuBufferSlice[parts.size()];
        Vector4f color = new Vector4f(1.0f, 1.0f, 1.0f, alpha);
        for (int i = 0; i < uniforms.length; i++) {
            uniforms[i] = RenderSystem.getDynamicUniforms().method_71106(matrices.get(i), color, new Vector3f(), (Matrix4fc) new Matrix4f());
            max = Math.max(max, parts.get(i).indices);
        }
        RenderSystem.class_5590 seq = RenderSystem.getSequentialBuffer(VertexFormat.class_5596.field_27382);
        GpuBuffer index = seq.method_68274(max);
        class_1044 atlas = class_310.method_1551().method_1531().method_4619(class_1059.field_5275);
        boolean own = projection != null;
        var view = !own && RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.method_71639();
        var depth = !own && RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.method_71640();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Hook schematic", view, OptionalInt.empty(), depth, OptionalDouble.empty())) {
            for (int step = solid ? 1 : 0; step < 2; step++) {
                pass.setPipeline(solid ? SOLID : step == 0 ? DEPTH : GHOST);
                RenderSystem.bindDefaultUniforms(pass);
                if (own) pass.setUniform("Projection", projection);
                pass.bindTexture("Sampler0", atlas.method_71659(), atlas.method_75484());
                pass.setIndexBuffer(index, seq.method_31924());
                for (int i = 0; i < uniforms.length; i++) {
                    SbMesh m = parts.get(i);
                    if (m.buffer == null) continue;
                    pass.setUniform("DynamicTransforms", uniforms[i]);
                    pass.setVertexBuffer(0, m.buffer);
                    pass.drawIndexed(0, 0, m.indices, 1);
                }
            }
        }
    }
}
