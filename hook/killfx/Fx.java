package hook.killfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import hook.halloween.HalloweenSky;
import hook.mixin.RenderPipelinesAccessor;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.class_1011;
import net.minecraft.class_1044;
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
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;

/**
 * The drawing side of the kill animations: lit solid shapes, skinned boxes, soft see-through sprites and glow.
 * Everything of one frame is collected first and then drawn with a handful of draw calls.
 * All coordinates go through the matrix {@link #m}, which ends in camera space (world axes, camera at 0,0,0).
 */
public final class Fx {
    // cells of the sprite sheet (256 px each, 8 per row)
    static final int SMOKE = 0, GLOW = 4, SPARK = 5, RING = 6, FLARE = 7, STAR = 8, MOON = 9, BURST = 10, STREAK = 11, WHITE = 12,
        RAYS = 13, SWIRL = 14, FLAME = 15, SLASH = 16, CRACK = 17, NOTE = 18, HEART = 19, SHADOW = 20, SHOCK = 21, SPEED = 22, TREAD = 23,
        SPIRAL = 24, DROP = 25, WISP = 26, BOLT = 27, TECH = 28, SKULL = 29;
    /** Comic words, two cells wide. */
    static final int POW = 0, BAM = 1, WHACK = 2, KO = 3, BONK = 4, SPLAT = 5, BEEP = 6, HIYA = 7, THREE = 8, TWO = 9, ONE = 10, LIFTOFF = 11,
        YEET = 12, FIESTA = 13, CRASH = 14, MOONWORD = 15;

    private static final class_2960 SHADER = class_2960.method_60655("hook", "core/killfx");
    private static final String BLOCKS = "#version 330\nlayout(std140) uniform Projection {\n    mat4 ProjMat;\n};\nlayout(std140) uniform KillFx {\n    mat4 ViewMat;\n    vec4 Depth;\n    vec4 Screen;\n};\n";
    private static final String VSH = BLOCKS + "in vec3 Position;\nin vec2 UV0;\nin vec4 Color;\nout vec2 uv;\nout vec4 tint;\nflat out float hard;\nvoid main() {\n    gl_Position = ProjMat * ViewMat * vec4(Position, 1.0);\n    hard = UV0.x > 1.5 ? 1.0 : 0.0;\n    uv = vec2(UV0.x - hard * 2.0, UV0.y);\n    tint = Color;\n}\n";
    private static final String FSH = BLOCKS + "uniform sampler2D Sampler0;\nuniform sampler2D DepthSampler;\nin vec2 uv;\nin vec4 tint;\nflat in float hard;\nout vec4 fragColor;\n"
        + "float lin(float z) {\n    float n = Depth.x;\n    float f = Depth.y;\n    return 2.0 * n * f / (f + n - (z * 2.0 - 1.0) * (f - n));\n}\n"
        + "void main() {\n    vec4 c = texture(Sampler0, uv) * tint;\n    float scene = lin(texture(DepthSampler, gl_FragCoord.xy / Screen.xy).r);\n    float me = lin(gl_FragCoord.z);\n"
        + "    if (hard < 0.5 && uv.y < 0.125 && uv.x < 0.5) {\n        // smoke: thin towards the light = bright side, thick = shaded side\n        vec2 a = dFdx(uv), b = dFdy(uv);\n"
        + "        vec2 d = (a / max(1e-7, length(a)) * Screen.z + b / max(1e-7, length(b)) * Screen.w) * 0.017;\n        float t = texture(Sampler0, uv + d).a * 0.6 + texture(Sampler0, uv + d * 1.9).a * 0.4;\n        float o = texture(Sampler0, uv - d * 1.3).a;\n"
        + "        c.rgb *= clamp(0.84 + 0.75 * (o - t), 0.5, 1.3);\n    }\n"
        + "    if (hard > 0.5) {\n        if (me > scene + 0.004 + me * 0.0025) discard;\n    } else {\n        // soft: fades where it touches blocks, so puffs never cut a hard line\n        c.a *= clamp((scene - me) / Depth.z, 0.0, 1.0) * smoothstep(0.2, 1.1, me);\n    }\n"
        + "    if (c.a < 0.003) discard;\n    fragColor = c;\n}\n";
    /** Solid things: paint, glass and metal mirror the sky. How shiny a corner is travels in its alpha. */
    private static final class_2960 GLOSS = class_2960.method_60655("hook", "core/killfx_gloss");
    private static final String GLOSS_V = BLOCKS + "in vec3 Position;\nin vec4 Color;\nout vec4 tint;\nout vec3 pos;\nvoid main() {\n    gl_Position = ProjMat * ViewMat * vec4(Position, 1.0);\n    pos = Position;\n    tint = Color;\n}\n";
    private static final String GLOSS_F = BLOCKS + "in vec4 tint;\nin vec3 pos;\nout vec4 fragColor;\nvoid main() {\n    vec3 c = tint.rgb;\n    float shine = (1.0 - tint.a) * 1.25;\n    if (shine > 0.01) {\n"
        + "        vec3 n = normalize(cross(dFdx(pos), dFdy(pos)));\n        if (dot(n, pos) > 0.0) n = -n;\n        vec3 v = normalize(pos), r = reflect(v, n), sun = vec3(0.36, 0.84, -0.41);\n"
        + "        float f = 0.05 + 0.95 * pow(1.0 - max(0.0, dot(-v, n)), 4.0);\n        vec3 sky = mix(vec3(0.86, 0.91, 0.97), vec3(0.30, 0.50, 0.86), clamp(r.y * 1.5, 0.0, 1.0));\n"
        + "        sky += 0.25 * smoothstep(0.75, 1.0, sin(r.x * 7.0 + r.z * 4.0)) * smoothstep(0.1, 0.5, r.y);\n        vec3 env = mix(vec3(0.20, 0.20, 0.17), sky, smoothstep(-0.06, 0.05, r.y)) * Depth.w;\n"
        + "        c = mix(c, env, shine * (0.08 + 0.62 * f)) + pow(max(0.0, dot(r, normalize(sun))), 60.0) * 1.3 * shine * Depth.w;\n    }\n    fragColor = vec4(c, 1.0);\n}\n";
    private static final class_12289 SOURCES = (id, type) -> SHADER.equals(id) ? type == ShaderType.VERTEX ? VSH : FSH : GLOSS.equals(id) ? type == ShaderType.VERTEX ? GLOSS_V : GLOSS_F : null;
    private static final RenderPipeline GLOSSY = RenderPipeline.builder(new RenderPipeline.Snippet[0]).withLocation(class_2960.method_60655("hook", "pipeline/killfx_gloss")).withVertexShader(GLOSS).withFragmentShader(GLOSS)
        .withUniform("Projection", class_10789.field_60031).withUniform("KillFx", class_10789.field_60031).withoutBlend().withDepthWrite(true).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withCull(false)
        .withVertexFormat(class_290.field_1576, VertexFormat.class_5596.field_27382).build();

    private static final RenderPipeline SOLID = plain("killfx_solid", "core/position_color", class_290.field_1576, false, null, true);
    private static final RenderPipeline SKIN = plain("killfx_skin", "core/position_tex_color", class_290.field_1575, true, BlendFunction.TRANSLUCENT, true);
    private static final RenderPipeline SOFT_ALPHA = soft("killfx_alpha", BlendFunction.TRANSLUCENT), SOFT_ADD = soft("killfx_add", BlendFunction.LIGHTNING);
    /** Used when the own shader does not compile: same picture, only hard edges where puffs touch blocks. */
    private static final RenderPipeline PLAIN_ALPHA = plain("killfx_alpha_plain", "core/position_tex_color", class_290.field_1575, true, BlendFunction.TRANSLUCENT, false),
        PLAIN_ADD = plain("killfx_add_plain", "core/position_tex_color", class_290.field_1575, true, BlendFunction.LIGHTNING, false);

    private static RenderPipeline plain(String name, String shader, VertexFormat format, boolean tex, BlendFunction blend, boolean depthWrite) {
        RenderPipeline.Snippet[] base = new RenderPipeline.Snippet[]{RenderPipelinesAccessor.hook$getTransformsSnippet()};
        RenderPipeline.Builder b = RenderPipeline.builder(base).withLocation(class_2960.method_60655("hook", "pipeline/" + name))
            .withVertexShader(shader).withFragmentShader(shader).withDepthWrite(depthWrite).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withCull(false)
            .withVertexFormat(format, VertexFormat.class_5596.field_27382);
        if (tex) b.withSampler("Sampler0");
        return (blend == null ? b.withoutBlend() : b.withBlend(blend)).build();
    }

    private static RenderPipeline soft(String name, BlendFunction blend) {
        return RenderPipeline.builder(new RenderPipeline.Snippet[0]).withLocation(class_2960.method_60655("hook", "pipeline/" + name)).withVertexShader(SHADER).withFragmentShader(SHADER)
            .withUniform("Projection", class_10789.field_60031).withUniform("KillFx", class_10789.field_60031).withSampler("Sampler0").withSampler("DepthSampler")
            .withBlend(blend).withDepthWrite(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withCull(false)
            .withVertexFormat(class_290.field_1575, VertexFormat.class_5596.field_27382).build();
    }

    private static GpuTexture atlas;
    private static GpuTextureView atlasView;
    private static GpuBuffer ubo;
    private static ByteBuffer data;
    private static volatile class_1011 loaded;
    private static volatile boolean loading;
    private static boolean softOk, glossOk, broken;
    /** Shadows and light on the real blocks; off at low detail. */
    final World world = new World();
    static boolean wantWorld = true;

    /** Reads the sprite sheet in the background, so the first kill does not stutter. */
    static void warmUp() {
        if (loading) return;
        loading = true;
        Thread t = new Thread(() -> {
            try (InputStream in = Fx.class.getResourceAsStream("/assets/hook/textures/killfx/atlas.png")) {
                loaded = class_1011.method_4309(in);
            } catch (Throwable e) {
                System.err.println("Hook: kill animation sprites missing: " + e);
            }
            try {
                Studio.load();
            } catch (Throwable e) {
                modelsBroken = true;
                System.err.println("Hook: kill animation models missing: " + e);
            }
        }, "Hook kill sprites");
        t.setDaemon(true);
        t.start();
    }

    static boolean ready() {
        return !broken && (atlasView != null || loaded != null);
    }

    static boolean softShader() {
        return softOk;
    }

    private static void ensure() {
        if (atlasView == null) {
            class_1011 img = loaded;
            atlas = RenderSystem.getDevice().createTexture(() -> "Hook kill sprites", 5, TextureFormat.RGBA8, img.method_4307(), img.method_4323(), 1, 1);
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(atlas, img);
            atlasView = RenderSystem.getDevice().createTextureView(atlas);
            img.close();
            loaded = null;
        }
        if (ubo == null) {
            ubo = RenderSystem.getDevice().createBuffer(() -> "Hook kill fx", 136, 96L);
            data = BufferUtils.createByteBuffer(96);
        }
    }

    // ------------------------------------------------------------------ one frame

    private final class_9799 solidBytes = new class_9799(1 << 20), alphaBytes = new class_9799(1 << 19), addBytes = new class_9799(1 << 19), topBytes = new class_9799(1 << 12);
    private final Map<class_2960, class_9799> skinBytes = new LinkedHashMap<>();
    private final Map<class_2960, class_287> skins = new LinkedHashMap<>();
    private class_287 solid, alpha, add, top;
    private final Matrix4f view = new Matrix4f();
    Matrix4f m = new Matrix4f();
    private final ArrayDeque<Matrix4f> stack = new ArrayDeque<>();
    private final ArrayDeque<Matrix4f> pool = new ArrayDeque<>();
    /** Camera axes in world space. */
    float rx, ry, rz, ux, uy, uz;
    /** How bright the place is, 0..1. */
    float bright = 1f;
    private float placeBright = 1f;
    /** Colour over skinned boxes and how strong (spirits). */
    int aura;
    float auraK;
    /** White flash over everything solid (when something gets hit). */
    float flash;
    /** Alpha of skinned boxes. */
    float ghost = 1f;
    private List<float[]> lights = new ArrayList<>();
    /** Detailed models; without them (old graphics card, low detail) the scenes use their simple shapes. */
    private final Studio studio = new Studio();
    private static boolean modelsBroken;
    static boolean wantModels = true;
    boolean models;
    /** 1 = the sun is up, and the colour of the ground. */
    float day = 1f;
    int land = 0x7A6A50;
    int quads;

    void begin() {
        view.set(HalloweenSky.view());
        rx = view.m00(); ry = view.m10(); rz = view.m20();
        ux = view.m01(); uy = view.m11(); uz = view.m21();
        solid = new class_287(solidBytes, VertexFormat.class_5596.field_27382, class_290.field_1576);
        alpha = new class_287(alphaBytes, VertexFormat.class_5596.field_27382, class_290.field_1575);
        add = new class_287(addBytes, VertexFormat.class_5596.field_27382, class_290.field_1575);
        top = new class_287(topBytes, VertexFormat.class_5596.field_27382, class_290.field_1575);
        skins.clear();
        quads = 0;
        softOk = compiled(SOFT_ALPHA, SOURCES) && compiled(SOFT_ADD, SOURCES);
        glossOk = compiled(GLOSSY, SOURCES);
        world.begin();
        models = false;
        if (wantModels && !modelsBroken) try {
            studio.begin();
            models = Studio.ready();
        } catch (Throwable t) {
            noModels(t);
        }
    }

    private void noModels(Throwable t) {
        modelsBroken = true;
        models = false;
        System.err.println("Hook: detailed kill animation models switched off: " + t);
        t.printStackTrace();
    }

    static boolean modelsReady() {
        return modelsBroken || !wantModels || Studio.ready();
    }

    static boolean compiled(RenderPipeline p, class_12289 sources) {
        try {
            return RenderSystem.getDevice().precompilePipeline(p, sources).isValid();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Starts the next scene: its own light, no leftovers of the one before. */
    void scene(double x, double y, double z, float yaw, float bright, float day) {
        world.scene(x, y, z, bright, day);
        while (!stack.isEmpty()) pop();
        m.identity().translate((float) x, (float) y, (float) z).rotateY(yaw);
        this.bright = bright;
        this.placeBright = bright;
        this.auraK = 0f;
        this.flash = 0f;
        this.ghost = 1f;
        this.day = day;
        // the models keep the old list until the frame is drawn
        lights = new ArrayList<>();
    }

    /** A model piece at the current place. */
    void model(Model.Part part, Studio.Style style) {
        if (models) studio.add(this, part, style, part.kind, null, null, lights);
    }

    /** A glowing see-through spirit, moved by its bones when it has some. */
    void spirit(Model.Part part, Studio.Style style, float[] bones) {
        if (models) studio.add(this, part, style, Studio.GHOST, null, bones, lights);
    }

    /** Many copies of one small model: each is three rows of its matrix (camera space) and a colour. */
    void crowd(Model.Part part, Studio.Style style, List<float[]> copies) {
        if (models && !copies.isEmpty()) studio.add(this, part, style, part.kind, copies, null, lights);
    }

    /** Where a copy of a crowd stands: the current matrix and its colour. */
    float[] copy(int rgb) {
        return new float[]{m.m00(), m.m10(), m.m20(), m.m30(), m.m01(), m.m11(), m.m21(), m.m31(), m.m02(), m.m12(), m.m22(), m.m32(), (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1f};
    }

    void push() {
        Matrix4f s = pool.isEmpty() ? new Matrix4f() : pool.pop();
        stack.push(s.set(m));
    }

    void pop() {
        Matrix4f s = stack.pop();
        m.set(s);
        pool.push(s);
    }

    /** A lamp: lights solid shapes and smoke near it. Position goes through the current matrix. */
    void light(float x, float y, float z, int rgb, float strength, float radius) {
        if (strength <= 0.01f) return;
        float[] l = {tx(x, y, z), ty(x, y, z), tz(x, y, z), (rgb >> 16 & 255) / 255f * strength, (rgb >> 8 & 255) / 255f * strength, (rgb & 255) / 255f * strength, radius};
        lights.add(l);
        world.lamp(l[0], l[1], l[2], l[3] * 0.8f, l[4] * 0.8f, l[5] * 0.8f, radius * 1.35f);
    }

    /** A lamp that shines on this scene's shapes only, not on the blocks. */
    void spot(float x, float y, float z, int rgb, float strength, float radius) {
        lights.add(new float[]{tx(x, y, z), ty(x, y, z), tz(x, y, z), (rgb >> 16 & 255) / 255f * strength, (rgb >> 8 & 255) / 255f * strength, (rgb & 255) / 255f * strength, radius});
    }

    /** Pressure wave: a ball shell that bends what is behind it. */
    void shock(float x, float y, float z, float radius, float width, float strength) {
        world.shock(tx(x, y, z), ty(x, y, z), tz(x, y, z), radius, width, strength);
    }

    float tx(float x, float y, float z) { return m.m00() * x + m.m10() * y + m.m20() * z + m.m30(); }

    float ty(float x, float y, float z) { return m.m01() * x + m.m11() * y + m.m21() * z + m.m31(); }

    float tz(float x, float y, float z) { return m.m02() * x + m.m12() * y + m.m22() * z + m.m32(); }

    void end() {
        try {
            ensure();
            class_276 target = class_310.method_1551().method_1522();
            Matrix4f proj = HalloweenSky.projection();
            data.clear();
            view.get(0, data);
            put(64, proj.m32() / (proj.m22() - 1f), proj.m32() / (proj.m22() + 1f), 0.45f, placeBright);
            float sx = rx * World.SUN.x + ry * World.SUN.y + rz * World.SUN.z, sy = ux * World.SUN.x + uy * World.SUN.y + uz * World.SUN.z;
            put(80, target.field_1482, target.field_1481, sx, sy);
            data.position(0);
            data.limit(96);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(ubo.slice(), data);
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().method_71106(new Matrix4f((Matrix4fc) RenderSystem.getModelViewMatrix()).mul(view), new Vector4f(1f, 1f, 1f, 1f), new Vector3f(), new Matrix4f());
            class_9801 solids = solid.method_60794();
            List<class_9801> bodies = new ArrayList<>();
            List<GpuTextureView> faces = new ArrayList<>();
            for (Map.Entry<class_2960, class_287> e : skins.entrySet()) {
                bodies.add(e.getValue().method_60794());
                faces.add(class_310.method_1551().method_1531().method_4619(e.getKey()).method_71659());
            }
            GpuBuffer solidVertices = solids == null ? null : SOLID.getVertexFormat().uploadImmediateVertexBuffer(solids.method_60818());
            if (models) try {
                studio.upload();
            } catch (Throwable t) {
                noModels(t);
            }
            if (wantWorld && world.ready()) {
                try {
                    try (RenderPass pass = world.shadows(proj, view, target)) {
                        if (solids != null) cast(pass, World.CASTER, solidVertices, solids, null);
                        if (models) studio.cast(pass, ubo, world.ubo());
                    }
                    for (int i = 0; i < bodies.size(); i++) {
                        class_9801 mesh = bodies.get(i);
                        if (mesh == null) continue;
                        GpuBuffer vertices = SKIN.getVertexFormat().uploadImmediateVertexBuffer(mesh.method_60818());
                        try (RenderPass pass = world.more()) {
                            cast(pass, World.CASTER_SKIN, vertices, mesh, faces.get(i));
                        }
                    }
                    world.apply(target);
                } catch (Throwable t) {
                    world.fail(t);
                }
            }
            try (class_9801 mesh = solids) {
                draw(mesh, solidVertices, glossOk ? GLOSSY : SOLID, transforms, null, target, true);
            }
            studio(Studio.SOLID, target);
            for (int i = 0; i < bodies.size(); i++) {
                try (class_9801 mesh = bodies.get(i)) {
                    draw(mesh, null, SKIN, transforms, faces.get(i), target, true);
                }
            }
            studio(Studio.GLASS, target);
            studio(Studio.GHOST, target);
            draw(alpha, softOk ? SOFT_ALPHA : PLAIN_ALPHA, transforms, atlasView, target, !softOk);
            draw(add, softOk ? SOFT_ADD : PLAIN_ADD, transforms, atlasView, target, !softOk);
            // words last, so no glow washes them out
            draw(top, softOk ? SOFT_ALPHA : PLAIN_ALPHA, transforms, atlasView, target, !softOk);
        } catch (Throwable t) {
            broken = true;
            System.err.println("Hook: kill animations switched off: " + t);
            t.printStackTrace();
        }
    }

    private void studio(int look, class_276 target) {
        if (!models || !studio.has(look)) return;
        GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.method_71639();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Hook kill models", color, OptionalInt.empty(), target.method_71640(), OptionalDouble.empty())) {
            studio.draw(pass, look, ubo);
        } catch (Throwable t) {
            noModels(t);
        }
    }

    private static void put(int at, float a, float b, float c, float d) {
        data.putFloat(at, a).putFloat(at + 4, b).putFloat(at + 8, c).putFloat(at + 12, d);
    }

    private void cast(RenderPass pass, RenderPipeline pipeline, GpuBuffer vertices, class_9801 mesh, GpuTextureView tex) {
        RenderSystem.class_5590 seq = RenderSystem.getSequentialBuffer(VertexFormat.class_5596.field_27382);
        int count = mesh.method_60822().comp_751();
        GpuBuffer index = seq.method_68274(count);
        pass.setPipeline(pipeline);
        pass.setUniform("KillWorld", world.ubo());
        if (tex != null) pass.bindTexture("Sampler0", tex, RenderSystem.getSamplerCache().method_75294(FilterMode.NEAREST));
        pass.setVertexBuffer(0, vertices);
        pass.setIndexBuffer(index, seq.method_31924());
        pass.drawIndexed(0, 0, count, 1);
    }

    private void draw(class_287 builder, RenderPipeline pipeline, GpuBufferSlice transforms, GpuTextureView tex, class_276 target, boolean depth) {
        try (class_9801 mesh = builder.method_60794()) {
            draw(mesh, null, pipeline, transforms, tex, target, depth);
        }
    }

    private void draw(class_9801 mesh, GpuBuffer uploaded, RenderPipeline pipeline, GpuBufferSlice transforms, GpuTextureView tex, class_276 target, boolean depth) {
        {
            if (mesh == null) return;
            GpuBuffer vertices = uploaded != null ? uploaded : pipeline.getVertexFormat().uploadImmediateVertexBuffer(mesh.method_60818());
            RenderSystem.class_5590 seq = RenderSystem.getSequentialBuffer(VertexFormat.class_5596.field_27382);
            int count = mesh.method_60822().comp_751();
            GpuBuffer index = seq.method_68274(count);
            GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.method_71639();
            try (RenderPass pass = depth
                ? RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Hook kill animation", color, OptionalInt.empty(), target.method_71640(), OptionalDouble.empty())
                : RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Hook kill animation", color, OptionalInt.empty())) {
                pass.setPipeline(pipeline);
                RenderSystem.bindDefaultUniforms(pass);
                if (depth && pipeline != GLOSSY) pass.setUniform("DynamicTransforms", transforms);
                else pass.setUniform("KillFx", ubo);
                if (tex != null) pass.bindTexture("Sampler0", tex, RenderSystem.getSamplerCache().method_75294(pipeline == SKIN ? FilterMode.NEAREST : FilterMode.LINEAR));
                if (!depth) pass.bindTexture("DepthSampler", target.method_71640(), RenderSystem.getSamplerCache().method_75294(FilterMode.NEAREST));
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(index, seq.method_31924());
                pass.drawIndexed(0, 0, count, 1);
            }
        }
    }

    // ------------------------------------------------------------------ light

    private static final float SX = 0.36f, SY = 0.84f, SZ = -0.41f;

    /** Colour of a surface point: daylight, lamps, a shiny spot and glow of its own. */
    /** Least light on every side: thin pictures would else be black on their shady side. */
    float even;

    int lit(int rgb, float nx, float ny, float nz, float px, float py, float pz, float shine, float glow) {
        float day = bright * (0.5f + 0.5f * Math.max(0f, nx * SX + ny * SY + nz * SZ) + 0.08f * ny);
        day = Math.max(day, bright * even);
        float lr = day, lg = day, lb = day;
        for (int i = 0; i < lights.size(); i++) {
            float[] l = lights.get(i);
            float dx = l[0] - px, dy = l[1] - py, dz = l[2] - pz, d2 = dx * dx + dy * dy + dz * dz;
            if (d2 >= l[6] * l[6]) continue;
            float d = (float) Math.sqrt(d2) + 1e-4f, a = 1f - d / l[6];
            a *= a * (0.25f + 0.75f * Math.max(0f, (nx * dx + ny * dy + nz * dz) / d));
            lr += l[3] * a;
            lg += l[4] * a;
            lb += l[5] * a;
        }
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        float s = 0f;
        if (shine > 0f && !glossOk) {
            float pl = (float) Math.sqrt(px * px + py * py + pz * pz) + 1e-4f, hx = SX - px / pl, hy = SY - py / pl, hz = SZ - pz / pl;
            float hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz) + 1e-4f, k = Math.max(0f, (nx * hx + ny * hy + nz * hz) / hl);
            k *= k;
            k *= k;
            k *= k;
            s = k * k * shine * (0.25f + 0.75f * bright);
            // sky mirrored at flat angles
            float rim = 1f - Math.abs(nx * px + ny * py + nz * pz) / pl;
            s += rim * rim * rim * shine * 0.4f * bright;
        }
        r = r * (lr + (1f - lr) * glow) + s;
        g = g * (lg + (1f - lg) * glow) + s;
        b = b * (lb + (1f - lb) * glow) + s;
        if (flash > 0f) {
            r += (1f - r) * flash;
            g += (1f - g) * flash;
            b += (1f - b) * flash;
        }
        return (glossOk ? 255 - c8(shine * 0.8f) : 255) << 24 | c8(r) << 16 | c8(g) << 8 | c8(b);
    }

    /** Smoke colour under the scene's light. */
    int litSoft(int argb, float px, float py, float pz) {
        float lr = 0.12f + 0.88f * bright, lg = lr, lb = lr;
        for (int i = 0; i < lights.size(); i++) {
            float[] l = lights.get(i);
            float dx = l[0] - px, dy = l[1] - py, dz = l[2] - pz, d2 = dx * dx + dy * dy + dz * dz;
            if (d2 >= l[6] * l[6]) continue;
            float a = 1f - (float) Math.sqrt(d2) / l[6];
            a *= a * 0.8f;
            lr += l[3] * a;
            lg += l[4] * a;
            lb += l[5] * a;
        }
        return argb & 0xFF000000 | c8((argb >> 16 & 255) / 255f * lr) << 16 | c8((argb >> 8 & 255) / 255f * lg) << 8 | c8((argb & 255) / 255f * lb);
    }

    private static int c8(float v) {
        return v <= 0f ? 0 : v >= 1f ? 255 : (int) (v * 255f + 0.5f);
    }

    static int mix(int a, int b, float t) {
        if (t <= 0f) return a;
        if (t >= 1f) return b;
        int out = 0;
        for (int s = 0; s < 32; s += 8) out |= (int) ((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * t + 0.5f) << s;
        return out;
    }

    static int a(float alpha, int rgb) {
        return c8(alpha) << 24 | rgb & 0xFFFFFF;
    }

    static int hue(float h, float s, float v) {
        return java.awt.Color.HSBtoRGB(h, s, v) & 0xFFFFFF;
    }

    // ------------------------------------------------------------------ solid shapes

    private final float[] p = new float[12];

    /** Flat quad, lit by its own normal (corners counter-clockwise seen from outside). */
    void quad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int rgb, float shine, float glow) {
        p[0] = tx(x0, y0, z0); p[1] = ty(x0, y0, z0); p[2] = tz(x0, y0, z0);
        p[3] = tx(x1, y1, z1); p[4] = ty(x1, y1, z1); p[5] = tz(x1, y1, z1);
        p[6] = tx(x2, y2, z2); p[7] = ty(x2, y2, z2); p[8] = tz(x2, y2, z2);
        p[9] = tx(x3, y3, z3); p[10] = ty(x3, y3, z3); p[11] = tz(x3, y3, z3);
        float ax = p[6] - p[0], ay = p[7] - p[1], az = p[8] - p[2], bx = p[9] - p[3], by = p[10] - p[4], bz = p[11] - p[5];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-9f) return;
        nx /= l; ny /= l; nz /= l;
        for (int i = 0; i < 12; i += 3) solid.method_22912(p[i], p[i + 1], p[i + 2]).method_39415(lit(rgb, nx, ny, nz, p[i], p[i + 1], p[i + 2], shine, glow));
        quads++;
    }

    void box(float x0, float y0, float z0, float x1, float y1, float z1, int rgb) {
        wedge(x0, x1, z0, z1, y0, x0, x1, z0, z1, y1, rgb, 0f, 0f);
    }

    void box(float x0, float y0, float z0, float x1, float y1, float z1, int rgb, float shine, float glow) {
        wedge(x0, x1, z0, z1, y0, x0, x1, z0, z1, y1, rgb, shine, glow);
    }

    /** Box whose top can be smaller or shifted: car cabins, fins, noses. */
    void wedge(float ax0, float ax1, float az0, float az1, float y0, float bx0, float bx1, float bz0, float bz1, float y1, int rgb, float shine, float glow) {
        quad(bx0, y1, bz0, bx0, y1, bz1, bx1, y1, bz1, bx1, y1, bz0, rgb, shine, glow);
        quad(ax0, y0, az0, ax1, y0, az0, ax1, y0, az1, ax0, y0, az1, rgb, shine, glow);
        quad(ax0, y0, az1, ax1, y0, az1, bx1, y1, bz1, bx0, y1, bz1, rgb, shine, glow);
        quad(ax1, y0, az0, ax0, y0, az0, bx0, y1, bz0, bx1, y1, bz0, rgb, shine, glow);
        quad(ax1, y0, az1, ax1, y0, az0, bx1, y1, bz0, bx1, y1, bz1, rgb, shine, glow);
        quad(ax0, y0, az0, ax0, y0, az1, bx0, y1, bz1, bx0, y1, bz0, rgb, shine, glow);
    }

    interface Paint {
        int at(int ring, int seg);
    }

    private final float[] ca = new float[130], sa = new float[130];

    /** Round shape: the outline (radius, height) turned around the Y axis, smoothly shaded. */
    void lathe(float[] r, float[] y, int seg, Paint paint, float shine, float glow) {
        for (int j = 0; j <= seg; j++) {
            ca[j] = (float) Math.cos(j * Math.PI * 2 / seg);
            sa[j] = (float) Math.sin(j * Math.PI * 2 / seg);
        }
        for (int i = 0; i + 1 < r.length; i++) {
            float dr = r[i + 1] - r[i], dy = y[i + 1] - y[i], len = (float) Math.sqrt(dr * dr + dy * dy);
            if (len < 1e-6f) continue;
            // blend with the neighbours unless the edge is sharp
            float nr = dy / len, ny = -dr / len;
            float[] n0 = blend(r, y, i - 1, nr, ny), n1 = blend(r, y, i + 1, nr, ny);
            for (int j = 0; j < seg; j++) {
                int rgb = paint.at(i, j);
                vert(r[i], y[i], j, n0, rgb, shine, glow);
                vert(r[i + 1], y[i + 1], j, n1, rgb, shine, glow);
                vert(r[i + 1], y[i + 1], j + 1, n1, rgb, shine, glow);
                vert(r[i], y[i], j + 1, n0, rgb, shine, glow);
                quads++;
            }
        }
    }

    private static float[] blend(float[] r, float[] y, int o, float nr, float ny) {
        if (o < 0 || o + 1 >= r.length) return new float[]{nr, ny};
        float dr = r[o + 1] - r[o], dy = y[o + 1] - y[o], len = (float) Math.sqrt(dr * dr + dy * dy);
        if (len < 1e-6f) return new float[]{nr, ny};
        float or = dy / len, oy = -dr / len;
        if (or * nr + oy * ny < 0.55f) return new float[]{nr, ny};
        float a = or + nr, b = oy + ny, l = (float) Math.sqrt(a * a + b * b);
        return new float[]{a / l, b / l};
    }

    private void vert(float r, float y, int j, float[] n, int rgb, float shine, float glow) {
        float x = r * ca[j], z = r * sa[j], px = tx(x, y, z), py = ty(x, y, z), pz = tz(x, y, z);
        float nx = n[0] * ca[j], ny = n[1], nz = n[0] * sa[j];
        float wx = m.m00() * nx + m.m10() * ny + m.m20() * nz, wy = m.m01() * nx + m.m11() * ny + m.m21() * nz, wz = m.m02() * nx + m.m12() * ny + m.m22() * nz;
        float l = (float) Math.sqrt(wx * wx + wy * wy + wz * wz) + 1e-9f;
        solid.method_22912(px, py, pz).method_39415(lit(rgb, wx / l, wy / l, wz / l, px, py, pz, shine, glow));
    }

    void lathe(float[] r, float[] y, int seg, int rgb, float shine, float glow) {
        lathe(r, y, seg, (i, j) -> rgb, shine, glow);
    }

    private static final float[][] BALL_R = new float[17][], BALL_Y = new float[17][];

    void ball(float x, float y, float z, float r, int rgb, int detail, float shine, float glow) {
        ball(x, y, z, r, r, r, (i, j) -> rgb, detail, shine, glow);
    }

    void ball(float x, float y, float z, float sx, float sy, float sz, Paint paint, int detail, float shine, float glow) {
        int n = Math.max(3, Math.min(16, detail));
        if (BALL_R[n] == null) {
            float[] a = new float[n + 1], b = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                a[i] = (float) Math.sin(Math.PI * i / n);
                b[i] = -(float) Math.cos(Math.PI * i / n);
            }
            BALL_Y[n] = b;
            BALL_R[n] = a;
        }
        push();
        m.translate(x, y, z).scale(sx, sy, sz);
        lathe(BALL_R[n], BALL_Y[n], n * 2, paint, shine, glow);
        pop();
    }

    /** Tube along Y with closed ends. */
    void tube(float r0, float y0, float r1, float y1, int seg, int rgb, float shine, float glow) {
        lathe(new float[]{0f, r0, r1, 0f}, new float[]{y0, y0, y1, y1}, seg, rgb, shine, glow);
    }

    /** Thin square bar between two points. */
    void bar(float x0, float y0, float z0, float x1, float y1, float z1, float w, int rgb, float shine, float glow) {
        Vector3f d = new Vector3f(x1 - x0, y1 - y0, z1 - z0);
        float len = d.length();
        if (len < 1e-5f) return;
        push();
        m.translate(x0, y0, z0).rotate(new org.joml.Quaternionf().rotationTo(new Vector3f(0f, 1f, 0f), d.div(len)));
        box(-w, 0f, -w, w, len, w, rgb, shine, glow);
        pop();
    }

    // ------------------------------------------------------------------ skinned boxes

    /** One picture on the skin, kept instead of drawn. */
    record Face(class_2960 tex, int tint, float[] c, float u0, float v0, float u1, float v1) {
    }

    private List<Face> tape;

    /** Everything this body would draw in this pose, around its feet. */
    List<Face> faces(Body who, float[] pose) {
        List<Face> out = new ArrayList<>();
        push();
        m.identity();
        tape = out;
        try {
            who.draw(this, pose);
        } finally {
            tape = null;
            pop();
        }
        return out;
    }

    private class_287 skin(class_2960 tex) {
        return skins.computeIfAbsent(tex, k -> new class_287(skinBytes.computeIfAbsent(k, x -> new class_9799(1 << 16)), VertexFormat.class_5596.field_27382, class_290.field_1575));
    }

    /** One textured face: corners top-left, top-right, bottom-right, bottom-left as seen from outside. */
    void face(class_2960 tex, int tint, float[] c, float u0, float v0, float u1, float v1) {
        if (tape != null) {
            float[] q = new float[12];
            for (int i = 0; i < 12; i += 3) {
                q[i] = tx(c[i], c[i + 1], c[i + 2]);
                q[i + 1] = ty(c[i], c[i + 1], c[i + 2]);
                q[i + 2] = tz(c[i], c[i + 1], c[i + 2]);
            }
            tape.add(new Face(tex, tint, q, u0, v0, u1, v1));
            return;
        }
        for (int i = 0; i < 12; i += 3) {
            p[i] = tx(c[i], c[i + 1], c[i + 2]);
            p[i + 1] = ty(c[i], c[i + 1], c[i + 2]);
            p[i + 2] = tz(c[i], c[i + 1], c[i + 2]);
        }
        // clockwise from outside, so the normal is the other way round
        float ax = p[6] - p[0], ay = p[7] - p[1], az = p[8] - p[2], bx = p[9] - p[3], by = p[10] - p[4], bz = p[11] - p[5];
        float nx = az * by - ay * bz, ny = ax * bz - az * bx, nz = ay * bx - ax * by, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-9f) return;
        nx /= l; ny /= l; nz /= l;
        class_287 b = skin(tex);
        for (int i = 0; i < 4; i++) {
            int k = i * 3, col = mix(lit(tint, nx, ny, nz, p[k], p[k + 1], p[k + 2], 0f, 0f), aura, auraK) & 0xFFFFFF | c8(ghost) << 24;
            b.method_22912(p[k], p[k + 1], p[k + 2]).method_22913(i == 0 || i == 3 ? u0 : u1, i < 2 ? v0 : v1).method_39415(col);
        }
        quads++;
    }

    /** A real block of the world (-0.5 to 0.5 in the current matrix): its own pictures and colours. */
    void block(Ground g) {
        for (int i = 0; i < 6; i++) if (g.sprite[i] != null) {
            float[] u = g.uv[i];
            face(g.atlas, g.tint[i], CUBE[i], u[0], u[1], u[2], u[3]);
        }
    }

    /** Pictures of a block: down, up, north, south, west, east. */
    static final class Ground {
        final class_2960 atlas = net.minecraft.class_1059.field_5275;
        final Object[] sprite = new Object[6];
        final float[][] uv = new float[6][];
        final int[] tint = new int[6];
    }

    private static final float H = 0.5f;
    private static final float[][] CUBE = {
        {-H, -H, H, H, -H, H, H, -H, -H, -H, -H, -H}, {-H, H, -H, H, H, -H, H, H, H, -H, H, H},
        {H, H, -H, -H, H, -H, -H, -H, -H, H, -H, -H}, {-H, H, H, H, H, H, H, -H, H, -H, -H, H},
        {-H, H, -H, -H, H, H, -H, -H, H, -H, -H, -H}, {H, H, H, H, H, -H, H, -H, -H, H, -H, H}};

    // ------------------------------------------------------------------ sprites and glow

    private static final float E = 1f / 256f;

    private static float cu(int cell, float u) {
        return ((cell & 7) + E + u * (1f - 2f * E)) / 8f;
    }

    private static float cv(int cell, float v) {
        return ((cell >> 3) + E + v * (1f - 2f * E)) / 8f;
    }

    private static void sv(class_287 b, float x, float y, float z, float u, float v, int argb, boolean hard) {
        b.method_22912(x, y, z).method_22913(hard && softOk ? u + 2f : u, v).method_39415(argb);
    }

    /** Sprite facing the camera, w and h are half sizes. */
    void sprite(boolean glow, float x, float y, float z, float w, float h, float rot, int cell, int argb, boolean hard) {
        if ((argb >>> 24) < 2) return;
        float px = tx(x, y, z), py = ty(x, y, z), pz = tz(x, y, z), c = (float) Math.cos(rot), s = (float) Math.sin(rot);
        card(glow ? add : alpha, px, py, pz, (rx * c + ux * s) * w, (ry * c + uy * s) * w, (rz * c + uz * s) * w, (ux * c - rx * s) * h, (uy * c - ry * s) * h, (uz * c - rz * s) * h,
            cu(cell, 0f), cv(cell, 0f), cu(cell, 1f), cv(cell, 1f), argb, hard);
    }

    void glow(float x, float y, float z, float size, int argb) {
        sprite(true, x, y, z, size, size, 0f, GLOW, argb, false);
    }

    /** Comic word, always readable. Size is half its height. */
    void word(int word, float x, float y, float z, float size, float rot, float opacity) {
        if (opacity <= 0.01f || size <= 0.001f) return;
        float px = tx(x, y, z), py = ty(x, y, z), pz = tz(x, y, z), c = (float) Math.cos(rot), s = (float) Math.sin(rot), w = size * 2f;
        int col = word % 4 * 2, row = 4 + word / 4;
        card(top, px, py, pz, (rx * c + ux * s) * w, (ry * c + uy * s) * w, (rz * c + uz * s) * w, (ux * c - rx * s) * size, (uy * c - ry * s) * size, (uz * c - rz * s) * size,
            (col + E) / 8f, (row + E) / 8f, (col + 2 - E) / 8f, (row + 1 - E) / 8f, a(opacity, 0xFFFFFF), true);
    }

    private void card(class_287 b, float px, float py, float pz, float ax, float ay, float az, float bx, float by, float bz, float u0, float v0, float u1, float v1, int argb, boolean hard) {
        sv(b, px - ax - bx, py - ay - by, pz - az - bz, u0, v1, argb, hard);
        sv(b, px + ax - bx, py + ay - by, pz + az - bz, u1, v1, argb, hard);
        sv(b, px + ax + bx, py + ay + by, pz + az + bz, u1, v0, argb, hard);
        sv(b, px - ax + bx, py - ay + by, pz - az + bz, u0, v0, argb, hard);
        quads++;
    }

    /** Streak between two points, always turned to the camera; the bright head is at the second point. */
    void streak(boolean glow, float x0, float y0, float z0, float x1, float y1, float z1, float w0, float w1, int cell, int c0, int c1, boolean hard) {
        if ((c0 >>> 24) < 2 && (c1 >>> 24) < 2) return;
        ray(glow ? add : alpha, tx(x0, y0, z0), ty(x0, y0, z0), tz(x0, y0, z0), tx(x1, y1, z1), ty(x1, y1, z1), tz(x1, y1, z1), w0, w1, cell, c0, c1, hard);
    }

    private void ray(class_287 b, float ax, float ay, float az, float bx, float by, float bz, float w0, float w1, int cell, int c0, int c1, boolean hard) {
        float dx = bx - ax, dy = by - ay, dz = bz - az, mx = (ax + bx) * 0.5f, my = (ay + by) * 0.5f, mz = (az + bz) * 0.5f;
        float nx = dy * mz - dz * my, ny = dz * mx - dx * mz, nz = dx * my - dy * mx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-6f) return;
        nx /= l; ny /= l; nz /= l;
        float u0 = cu(cell, 0f), u1 = cu(cell, 1f), v0 = cv(cell, 0f), v1 = cv(cell, 1f);
        sv(b, ax - nx * w0, ay - ny * w0, az - nz * w0, u0, v1, c0, hard);
        sv(b, ax + nx * w0, ay + ny * w0, az + nz * w0, u1, v1, c0, hard);
        sv(b, bx + nx * w1, by + ny * w1, bz + nz * w1, u1, v0, c1, hard);
        sv(b, bx - nx * w1, by - ny * w1, bz - nz * w1, u0, v0, c1, hard);
        quads++;
    }

    /** Thin bright line of even width. */
    void beam(float x0, float y0, float z0, float x1, float y1, float z1, float w, int argb) {
        class_287 b = add;
        float ax = tx(x0, y0, z0), ay = ty(x0, y0, z0), az = tz(x0, y0, z0), bx = tx(x1, y1, z1), by = ty(x1, y1, z1), bz = tz(x1, y1, z1);
        float dx = bx - ax, dy = by - ay, dz = bz - az, mx = (ax + bx) * 0.5f, my = (ay + by) * 0.5f, mz = (az + bz) * 0.5f;
        float nx = dy * mz - dz * my, ny = dz * mx - dx * mz, nz = dx * my - dy * mx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-6f) return;
        nx *= w / l; ny *= w / l; nz *= w / l;
        float u = cu(WHITE, 0.5f), v = cv(WHITE, 0.5f);
        sv(b, ax - nx, ay - ny, az - nz, u, v, argb, true);
        sv(b, ax + nx, ay + ny, az + nz, u, v, argb, true);
        sv(b, bx + nx, by + ny, bz + nz, u, v, argb, true);
        sv(b, bx - nx, by - ny, bz - nz, u, v, argb, true);
        quads++;
    }

    /** See-through quad in the current matrix (glass, slashes); first two corners take c0, the others c1. */
    void sheet(boolean glow, float[] c, int cell, int c0, int c1, boolean hard) {
        class_287 b = glow ? add : alpha;
        for (int i = 0; i < 4; i++) {
            int k = i * 3;
            sv(b, tx(c[k], c[k + 1], c[k + 2]), ty(c[k], c[k + 1], c[k + 2]), tz(c[k], c[k + 1], c[k + 2]), cu(cell, i == 0 || i == 3 ? 0f : 1f), cv(cell, i < 2 ? 0f : 1f), i < 2 ? c0 : c1, hard);
        }
        quads++;
    }

    /** See-through quad in the current matrix with its own colour at every corner. */
    void four(boolean glow, float x0, float y0, float z0, int c0, float x1, float y1, float z1, int c1, float x2, float y2, float z2, int c2, float x3, float y3, float z3, int c3) {
        if (((c0 | c1 | c2 | c3) >>> 24) == 0) return;
        class_287 b = glow ? add : alpha;
        float u = cu(WHITE, 0.5f), v = cv(WHITE, 0.5f);
        sv(b, tx(x0, y0, z0), ty(x0, y0, z0), tz(x0, y0, z0), u, v, c0, true);
        sv(b, tx(x1, y1, z1), ty(x1, y1, z1), tz(x1, y1, z1), u, v, c1, true);
        sv(b, tx(x2, y2, z2), ty(x2, y2, z2), tz(x2, y2, z2), u, v, c2, true);
        sv(b, tx(x3, y3, z3), ty(x3, y3, z3), tz(x3, y3, z3), u, v, c3, true);
        quads++;
    }

    /** Flat sprite lying in the current matrix' XZ plane. */
    void flat(boolean glow, float x, float y, float z, float size, float rot, int cell, int argb, boolean hard) {
        if ((argb >>> 24) < 2) return;
        float c = (float) Math.cos(rot) * size, s = (float) Math.sin(rot) * size;
        sheet(glow, new float[]{x - c + s, y, z - s - c, x + c + s, y, z + s - c, x + c - s, y, z + s + c, x - c - s, y, z - s + c}, cell, argb, argb, hard);
    }

    /** See-through round wall (tractor beam, shock dome): colours from bottom to top. */
    void cone(boolean glow, float r0, float y0, float r1, float y1, int seg, int c0, int c1, float turn, float stripes) {
        class_287 b = glow ? add : alpha;
        float u = cu(WHITE, 0.5f), v = cv(WHITE, 0.5f);
        for (int j = 0; j < seg; j++) {
            double a0 = j * Math.PI * 2 / seg + turn, a1 = (j + 1) * Math.PI * 2 / seg + turn;
            float k = stripe(j, seg, stripes), k2 = stripe(j + 1, seg, stripes);
            float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0), x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
            corner(b, x0 * r0, y0, z0 * r0, u, v, c0, k);
            corner(b, x1 * r0, y0, z1 * r0, u, v, c0, k2);
            corner(b, x1 * r1, y1, z1 * r1, u, v, c1, k2);
            corner(b, x0 * r1, y1, z0 * r1, u, v, c1, k);
            quads++;
        }
    }

    private static float stripe(int j, int seg, float amount) {
        return amount <= 0f ? 1f : 1f - amount * (0.5f + 0.5f * (float) Math.sin(j * Math.PI * 2 / seg * 7));
    }

    private void corner(class_287 b, float x, float y, float z, float u, float v, int argb, float k) {
        sv(b, tx(x, y, z), ty(x, y, z), tz(x, y, z), u, v, argb & 0xFFFFFF | (int) ((argb >>> 24) * k) << 24, false);
    }

    /** One corner of a ground decal in camera space. */
    void groundVertex(boolean glow, float px, float py, float pz, int cell, float u, float v, int argb) {
        sv(glow ? add : alpha, px, py, pz, cu(cell, u), cv(cell, v), argb, true);
    }

    /** Particle in camera space; with a direction it is stretched along it. */
    void particle(boolean glow, float px, float py, float pz, float size, float rot, float dx, float dy, float dz, int cell, int argb) {
        class_287 b = glow ? add : alpha;
        if (dx != 0f || dy != 0f || dz != 0f) {
            ray(b, px - dx, py - dy, pz - dz, px, py, pz, size * 0.4f, size, cell, argb, argb, false);
            return;
        }
        float c = (float) Math.cos(rot) * size, s = (float) Math.sin(rot) * size;
        card(b, px, py, pz, rx * c + ux * s, ry * c + uy * s, rz * c + uz * s, ux * c - rx * s, uy * c - ry * s, uz * c - rz * s, cu(cell, 0f), cv(cell, 0f), cu(cell, 1f), cv(cell, 1f), argb, false);
    }
}
