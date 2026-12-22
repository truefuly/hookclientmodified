package hook.killfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import hook.halloween.HalloweenSky;
import hook.killfx.look.CosmeticSink;
import hook.killfx.look.fx.VertexSink;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.class_10789;
import net.minecraft.class_12289;
import net.minecraft.class_276;
import net.minecraft.class_287;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_9799;
import net.minecraft.class_9801;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;

/**
 * Draws what the Visuals module shows: coloured shapes (wings, headwear, auras, target markers) and effects made by a
 * shader (jump circles, totem pops, trails, hits). Everything is in camera space: world axes, camera at 0,0,0.
 * One frame is collected first and then drawn with at most six draw calls.
 */
final class LookFx implements CosmeticSink {
    static final int JUMP = 0, TOTEM = 1, TRAIL = 2, HIT = 3;
    private static final String[] NAMES = {"jumpring", "totemfx", "trailfx", "hitfx"};
    private static final String BLOCK = "#version 330\nlayout(std140) uniform Projection {\n    mat4 ProjMat;\n};\nlayout(std140) uniform HookLook {\n    mat4 ViewMat;\n    vec4 Time;\n    vec4 Second;\n};\n";
    private static final String FLAT_V = BLOCK + "in vec3 Position;\nin vec4 Color;\nout vec4 tint;\nvoid main() {\n    gl_Position = ProjMat * ViewMat * vec4(Position, 1.0);\n    tint = Color;\n}\n";
    private static final String FLAT_F = "#version 330\nin vec4 tint;\nout vec4 fragColor;\nvoid main() {\n    if (tint.a < 0.004) discard;\n    fragColor = tint;\n}\n";
    // the two extra values of a corner travel as whole numbers in the light slot
    private static final String FX_V = BLOCK + "in vec3 Position;\nin vec4 Color;\nin vec2 UV0;\nin ivec2 UV2;\nout vec2 vUV;\nout vec4 vColor;\nout vec2 vAux;\nvoid main() {\n    gl_Position = ProjMat * ViewMat * vec4(Position, 1.0);\n"
        + "    vUV = UV0;\n    vColor = Color;\n    vAux = vec2(float(UV2.x) / 2048.0, float(UV2.y) / 256.0);\n}\n";
    private static final Map<String, String> TEXT = new HashMap<>();
    private static final class_12289 SOURCES = (id, type) -> {
        String name = id.method_12832();
        if (name.equals("core/look_flat")) return type == ShaderType.VERTEX ? FLAT_V : FLAT_F;
        return type == ShaderType.VERTEX ? FX_V : TEXT.computeIfAbsent(name, LookFx::text);
    };

    private static String text(String name) {
        try (InputStream in = LookFx.class.getResourceAsStream("/assets/hook/look/" + name.substring(name.lastIndexOf('_') + 1) + ".fsh")) {
            return BLOCK + "#define uTime Time.x\n#define uStyle int(Time.y + 0.5)\n#define uColor2 Second.rgb\n" + new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private static final RenderPipeline SOLID = pipeline("look_solid", "look_flat", null, class_290.field_1576, VertexFormat.class_5596.field_27382);
    private static final RenderPipeline GLASS = pipeline("look_glass", "look_flat", BlendFunction.TRANSLUCENT, class_290.field_1576, VertexFormat.class_5596.field_27382);
    private static final RenderPipeline[] EFFECTS = new RenderPipeline[NAMES.length];

    static {
        for (int i = 0; i < NAMES.length; i++) EFFECTS[i] = pipeline("look_" + NAMES[i], "look_" + NAMES[i], BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, class_290.field_20888, VertexFormat.class_5596.field_27379);
    }

    private static RenderPipeline pipeline(String name, String shader, BlendFunction blend, VertexFormat format, VertexFormat.class_5596 mode) {
        class_2960 id = class_2960.method_60655("hook", "core/" + shader);
        RenderPipeline.Builder b = RenderPipeline.builder(new RenderPipeline.Snippet[0]).withLocation(class_2960.method_60655("hook", "pipeline/" + name)).withVertexShader(id).withFragmentShader(id)
            .withUniform("Projection", class_10789.field_60031).withUniform("HookLook", class_10789.field_60031).withDepthWrite(blend == null).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withCull(false)
            .withVertexFormat(format, mode);
        return (blend == null ? b.withoutBlend() : b.withBlend(blend)).build();
    }

    private static GpuBuffer ubo;
    private static ByteBuffer data;
    private static boolean broken;

    /** Camera axes in world space. */
    final float[] right = new float[3], up = new float[3];
    int quads;

    // shapes: four corners and four colours each
    private float[] place = new float[12 * 2048];
    private int[] color = new int[4 * 2048];
    private int count;
    // effects: per program 11 numbers a corner
    private final float[][] corners = new float[NAMES.length][11 * 1024];
    private final int[] used = new int[NAMES.length];
    private final class_9799 solidBytes = new class_9799(1 << 16), glassBytes = new class_9799(1 << 16), effectBytes = new class_9799(1 << 16);
    private long[] order = new long[2048];

    static boolean ready() {
        return !broken && HalloweenSky.hasMatrices();
    }

    void begin() {
        Matrix4f v = HalloweenSky.view();
        this.right[0] = v.m00(); this.right[1] = v.m10(); this.right[2] = v.m20();
        this.up[0] = v.m01(); this.up[1] = v.m11(); this.up[2] = v.m21();
        this.count = 0;
        this.quads = 0;
        Arrays.fill(this.used, 0);
        tilt(null, null);
    }

    // ------------------------------------------------------------------ shapes

    private float[] turn;
    private double[] around;

    /** Turns all following shapes around a point (row by row), null = as they are. */
    void tilt(float[] rows, double[] point) {
        this.turn = rows;
        this.around = point;
    }

    @Override
    public void quad(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
        if (((ca | cb | cc | cd) >>> 24) == 0 || this.count >= 60000) return;
        if (this.count * 4 == this.color.length) {
            this.place = Arrays.copyOf(this.place, this.place.length * 2);
            this.color = Arrays.copyOf(this.color, this.color.length * 2);
        }
        int at = this.count * 12, k = this.count * 4;
        put(at, a);
        put(at + 3, b);
        put(at + 6, c);
        put(at + 9, d);
        this.color[k] = ca;
        this.color[k + 1] = cb;
        this.color[k + 2] = cc;
        this.color[k + 3] = cd;
        this.count++;
    }

    private void put(int at, double[] p) {
        if (this.turn == null) {
            for (int i = 0; i < 3; i++) this.place[at + i] = (float) p[i];
            return;
        }
        double x = p[0] - this.around[0], y = p[1] - this.around[1], z = p[2] - this.around[2];
        for (int i = 0; i < 3; i++) this.place[at + i] = (float) (this.around[i] + this.turn[i * 3] * x + this.turn[i * 3 + 1] * y + this.turn[i * 3 + 2] * z);
    }

    private static boolean solid(int a, int b, int c, int d) {
        return (a >>> 24) >= 250 && (b >>> 24) >= 250 && (c >>> 24) >= 250 && (d >>> 24) >= 250;
    }

    // ------------------------------------------------------------------ effects

    private final VertexSink[] sinks = {sink(0), sink(1), sink(2), sink(3)};

    private VertexSink sink(int kind) {
        return (x, y, z, u, v, r, g, b, a, part, k) -> {
            int at = this.used[kind];
            float[] c = this.corners[kind];
            if (at + 11 > c.length) this.corners[kind] = c = Arrays.copyOf(c, c.length * 2);
            c[at] = x; c[at + 1] = y; c[at + 2] = z; c[at + 3] = u; c[at + 4] = v; c[at + 5] = r; c[at + 6] = g; c[at + 7] = b; c[at + 8] = a; c[at + 9] = part; c[at + 10] = k;
            this.used[kind] = at + 11;
        };
    }

    VertexSink effect(int kind) {
        return this.sinks[kind];
    }

    private static int c8(float v) {
        return v <= 0f ? 0 : v >= 1f ? 255 : (int) (v * 255f + 0.5f);
    }

    private static int s16(float v) {
        return Math.max(-32768, Math.min(32767, Math.round(v)));
    }

    // ------------------------------------------------------------------ drawing

    /** time: seconds for the shaders, style: which jump circle, second: its second colour. */
    void end(float time, int style, int second) {
        try {
            if (ubo == null) {
                ubo = RenderSystem.getDevice().createBuffer(() -> "Hook visuals", 136, 96L);
                data = BufferUtils.createByteBuffer(96);
            }
            data.clear();
            HalloweenSky.view().get(0, data);
            data.putFloat(64, time).putFloat(68, style).putFloat(72, 0f).putFloat(76, 0f);
            data.putFloat(80, (second >> 16 & 255) / 255f).putFloat(84, (second >> 8 & 255) / 255f).putFloat(88, (second & 255) / 255f).putFloat(92, 1f);
            data.position(0);
            data.limit(96);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(ubo.slice(), data);
            shapes();
            for (int i = 0; i < NAMES.length; i++) if (this.used[i] > 0 && Fx.compiled(EFFECTS[i], SOURCES)) {
                class_287 out = new class_287(this.effectBytes, VertexFormat.class_5596.field_27379, class_290.field_20888);
                float[] c = this.corners[i];
                for (int k = 0; k < this.used[i]; k += 11)
                    out.method_22912(c[k], c[k + 1], c[k + 2]).method_1336(c8(c[k + 5]), c8(c[k + 6]), c8(c[k + 7]), c8(c[k + 8])).method_22913(c[k + 3], c[k + 4]).method_22921(s16(c[k + 9] * 2048f), s16(c[k + 10] * 256f));
                this.quads += this.used[i] / 66;
                draw(out, EFFECTS[i], VertexFormat.class_5596.field_27379);
            }
        } catch (Throwable t) {
            broken = true;
            System.err.println("Hook: visuals switched off: " + t);
            t.printStackTrace();
        }
    }

    private void shapes() {
        if (this.count == 0 || !Fx.compiled(SOLID, SOURCES) || !Fx.compiled(GLASS, SOURCES)) return;
        class_287 solid = new class_287(this.solidBytes, VertexFormat.class_5596.field_27382, class_290.field_1576), glass = new class_287(this.glassBytes, VertexFormat.class_5596.field_27382, class_290.field_1576);
        if (this.order.length < this.count) this.order = new long[this.color.length / 4];
        int see = 0;
        for (int i = 0; i < this.count; i++) {
            int k = i * 4, p = i * 12;
            if (solid(this.color[k], this.color[k + 1], this.color[k + 2], this.color[k + 3])) {
                corners(solid, i);
                continue;
            }
            float x = this.place[p] + this.place[p + 6], y = this.place[p + 1] + this.place[p + 7], z = this.place[p + 2] + this.place[p + 8];
            // far ones first
            this.order[see++] = (long) (Integer.MAX_VALUE - Float.floatToIntBits(x * x + y * y + z * z)) << 32 | i;
        }
        Arrays.sort(this.order, 0, see);
        for (int i = 0; i < see; i++) corners(glass, (int) this.order[i]);
        this.quads += this.count;
        draw(solid, SOLID, VertexFormat.class_5596.field_27382);
        draw(glass, GLASS, VertexFormat.class_5596.field_27382);
    }

    private void corners(class_287 out, int i) {
        for (int j = 0; j < 4; j++) {
            int p = i * 12 + j * 3;
            out.method_22912(this.place[p], this.place[p + 1], this.place[p + 2]).method_39415(this.color[i * 4 + j]);
        }
    }

    private static void draw(class_287 builder, RenderPipeline pipeline, VertexFormat.class_5596 mode) {
        try (class_9801 mesh = builder.method_60794()) {
            if (mesh == null) return;
            class_276 target = class_310.method_1551().method_1522();
            GpuBuffer vertices = pipeline.getVertexFormat().uploadImmediateVertexBuffer(mesh.method_60818());
            RenderSystem.class_5590 seq = RenderSystem.getSequentialBuffer(mode);
            int count = mesh.method_60822().comp_751();
            GpuBuffer index = seq.method_68274(count);
            GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.method_71639();
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Hook visuals", color, OptionalInt.empty(), target.method_71640(), OptionalDouble.empty())) {
                pass.setPipeline(pipeline);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("HookLook", ubo);
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(index, seq.method_31924());
                pass.drawIndexed(0, 0, count, 1);
            }
        }
    }
}
