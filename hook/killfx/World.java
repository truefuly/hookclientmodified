package hook.killfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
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
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.class_10789;
import net.minecraft.class_12289;
import net.minecraft.class_276;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;

/**
 * What the scenes do to the real world around them: their shadows fall on the blocks, their lamps and explosions light
 * the blocks up, and shock waves bend the picture. One pass over the finished world, before the scene itself is drawn.
 */
final class World {
    private static final int SIZE = 1024, LAMPS = 8, SHOCKS = 4, BYTES = 64 * 2 + 16 * 5 + 32 * LAMPS + 32 * SHOCKS;
    /** Half the area (blocks) that gets shadows. */
    private static final float REACH = 17f;
    static final Vector3f SUN = new Vector3f(0.36f, 0.84f, -0.41f).normalize();

    private static final class_2960 CAST = class_2960.method_60655("hook", "core/killfx_cast"), CAST_SKIN = class_2960.method_60655("hook", "core/killfx_cast_skin"), WORLD = class_2960.method_60655("hook", "core/killfx_world");
    private static final String BLOCK = "#version 330\nlayout(std140) uniform KillWorld {\n    mat4 Inv;\n    mat4 ShadowMat;\n    vec4 Info;\n    vec4 Size;\n    vec4 Sun;\n    vec4 Right;\n    vec4 Up;\n    vec4 Lamp[16];\n    vec4 Shock[8];\n};\n";
    private static final String CAST_V = BLOCK + "in vec3 Position;\nout float high;\nvoid main() {\n    vec4 p = ShadowMat * vec4(Position, 1.0);\n    gl_Position = vec4(p.xy, 0.0, 1.0);\n    high = p.z;\n}\n";
    private static final String CAST_F = "#version 330\nin float high;\nout vec4 fragColor;\nvoid main() {\n    fragColor = vec4(1.0, clamp(high, 0.0, 1.0), 0.0, 1.0);\n}\n";
    private static final String CAST_SKIN_V = BLOCK + "in vec3 Position;\nin vec2 UV0;\nin vec4 Color;\nout float high;\nout vec2 uv;\nout float see;\nvoid main() {\n    vec4 p = ShadowMat * vec4(Position, 1.0);\n    gl_Position = vec4(p.xy, 0.0, 1.0);\n    high = p.z;\n    uv = UV0;\n    see = Color.a;\n}\n";
    private static final String CAST_SKIN_F = "#version 330\nuniform sampler2D Sampler0;\nin float high;\nin vec2 uv;\nin float see;\nout vec4 fragColor;\nvoid main() {\n    if (texture(Sampler0, uv).a * see < 0.5) discard;\n    fragColor = vec4(1.0, clamp(high, 0.0, 1.0), 0.0, 1.0);\n}\n";
    private static final String WORLD_V = "#version 330\nvoid main() {\n    vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);\n    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);\n}\n";
    private static final String WORLD_F = BLOCK + """
        uniform sampler2D ColorSampler;
        uniform sampler2D DepthSampler;
        uniform sampler2D ShadowSampler;
        out vec4 fragColor;
        const vec2 TAPS[12] = vec2[](vec2(-0.326, -0.406), vec2(-0.840, -0.074), vec2(-0.696, 0.457), vec2(-0.203, 0.621), vec2(0.962, -0.195), vec2(0.473, -0.480),
            vec2(0.519, 0.767), vec2(0.185, -0.893), vec2(0.507, 0.064), vec2(0.896, 0.412), vec2(-0.322, -0.933), vec2(-0.792, -0.598));
        void main() {
            vec2 suv = gl_FragCoord.xy / Size.xy;
            float z = texture(DepthSampler, suv).r;
            vec4 h = Inv * vec4(vec3(suv, z) * 2.0 - 1.0, 1.0);
            vec3 p = h.xyz / h.w;
            float far = length(p);
            vec3 ray = p / far;
            vec2 bend = vec2(0.0);
            float rim = 0.0;
            for (int i = 0; i < int(Info.z); i++) {
                vec3 c = Shock[i * 2].xyz;
                float b = dot(c, ray);
                if (b < 0.2 || b - Shock[i * 2].w > far) continue;
                vec3 q = ray * b - c;
                float d = length(q), e = (d - Shock[i * 2].w) / Shock[i * 2 + 1].x;
                if (abs(e) >= 1.0 || d < 0.001) continue;
                float k = 1.0 - e * e;
                k *= k * Shock[i * 2 + 1].y;
                bend -= vec2(dot(q, Right.xyz), dot(q, Up.xyz)) / d * k / max(1.0, b * 0.12) * vec2(Size.y / Size.x, 1.0);
                rim += k;
            }
            vec3 col = texture(ColorSampler, suv + bend).rgb;
            if (rim > 0.0005) {
                // light of different colours bends differently
                col.r = texture(ColorSampler, suv + bend * 1.22).r;
                col.b = texture(ColorSampler, suv + bend * 0.78).b;
                col *= 1.0 + rim * 3.0;
            }
            vec3 n = cross(dFdx(p), dFdy(p));
            if (z < 0.999999 && dot(n, n) > 0.0) {
                n = normalize(n);
                if (dot(n, p) > 0.0) n = -n;
                vec3 light = vec3(0.0);
                for (int i = 0; i < int(Info.y); i++) {
                    vec3 d = Lamp[i * 2].xyz - p;
                    float l = length(d), a = 1.0 - l / Lamp[i * 2].w;
                    if (a <= 0.0) continue;
                    light += Lamp[i * 2 + 1].rgb * (a * a * (0.3 + 0.7 * max(0.0, dot(n, d) / l)));
                }
                vec3 s = (ShadowMat * vec4(p + n * 0.04, 1.0)).xyz;
                float edge = max(abs(s.x), abs(s.y)), dark = 0.0;
                if (edge < 1.0 && Info.w > 0.0 && p.y < Size.z) {
                    vec2 at = s.xy * 0.5 + 0.5;
                    float turn = fract(sin(dot(floor(gl_FragCoord.xy), vec2(12.9898, 78.233))) * 43758.5453) * 6.2832;
                    mat2 rot = mat2(cos(turn), sin(turn), -sin(turn), cos(turn));
                    vec2 sum = vec2(0.0);
                    for (int i = 0; i < 6; i++) sum += texture(ShadowSampler, at + TAPS[i * 2] * 0.007).rg;
                    if (sum.x > 0.0) {
                        // the higher it hangs, the softer its shadow
                        float wide = mix(0.0012, 0.013, clamp(sum.y / sum.x - s.z, 0.0, 1.0));
                        for (int i = 0; i < 12; i++) dark += texture(ShadowSampler, at + rot * TAPS[i] * wide).r;
                        dark *= Info.w / 12.0 * smoothstep(0.0, 0.25, dot(n, Sun.xyz)) * smoothstep(1.0, 0.85, edge) * smoothstep(Size.z, Size.z - 0.6, p.y);
                    }
                }
                vec3 own = clamp(col / max(0.3, Info.x), 0.0, 1.0);
                col = col * (1.0 - dark / (1.0 + 1.5 * dot(light, vec3(0.333)))) + own * light;
            }
            fragColor = vec4(col, 1.0);
        }
        """;
    private static final class_12289 SOURCES = (id, type) -> {
        boolean v = type == ShaderType.VERTEX;
        return CAST.equals(id) ? v ? CAST_V : CAST_F : CAST_SKIN.equals(id) ? v ? CAST_SKIN_V : CAST_SKIN_F : WORLD.equals(id) ? v ? WORLD_V : WORLD_F : null;
    };

    static final RenderPipeline CASTER = base("killfx_cast", CAST).withVertexFormat(class_290.field_1576, VertexFormat.class_5596.field_27382).build(),
        CASTER_SKIN = base("killfx_cast_skin", CAST_SKIN).withSampler("Sampler0").withVertexFormat(class_290.field_1575, VertexFormat.class_5596.field_27382).build(),
        PASS = base("killfx_world", WORLD).withSampler("ColorSampler").withSampler("DepthSampler").withSampler("ShadowSampler").withVertexFormat(class_290.field_60033, VertexFormat.class_5596.field_27379).build();

    private static RenderPipeline.Builder base(String name, class_2960 shader) {
        return RenderPipeline.builder(new RenderPipeline.Snippet[0]).withLocation(class_2960.method_60655("hook", "pipeline/" + name)).withVertexShader(shader).withFragmentShader(shader)
            .withUniform("KillWorld", class_10789.field_60031).withoutBlend().withDepthWrite(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withCull(false);
    }

    private GpuTexture shadow, copy;
    private GpuTextureView shadowView, copyView;
    private GpuBuffer ubo;
    private ByteBuffer data;
    private boolean ok, broken;
    /** Camera space: position + radius, colour + how much it matters. */
    private final List<float[]> lamps = new ArrayList<>(), shocks = new ArrayList<>();
    private float x, y, z, bright, dark;

    void begin() {
        lamps.clear();
        shocks.clear();
        ok = !broken && Fx.compiled(CASTER, SOURCES) && Fx.compiled(CASTER_SKIN, SOURCES) && Fx.compiled(PASS, SOURCES);
    }

    boolean ready() {
        return ok;
    }

    /** Where shadows are wanted; the newest scene wins. */
    void scene(double x, double y, double z, float bright, float day) {
        this.x = (float) x;
        this.y = (float) y;
        this.z = (float) z;
        this.bright = bright;
        this.dark = 0.2f + 0.38f * day;
    }

    void lamp(float x, float y, float z, float r, float g, float b, float radius) {
        lamps.add(new float[]{x, y, z, radius, r, g, b, (r + g + b) * radius});
    }

    void shock(float x, float y, float z, float radius, float width, float strength) {
        if (shocks.size() < SHOCKS && strength > 0.0005f) shocks.add(new float[]{x, y, z, radius, width, strength, 0f, 0f});
    }

    /** Fills the buffers and opens the shadow picture; the caller draws everything solid into it. */
    RenderPass shadows(Matrix4f proj, Matrix4f view, class_276 target) {
        var dev = RenderSystem.getDevice();
        int w = target.field_1482, h = target.field_1481;
        if (ubo == null) {
            ubo = dev.createBuffer(() -> "Hook kill world", 136, (long) BYTES);
            data = BufferUtils.createByteBuffer(BYTES);
            shadow = dev.createTexture(() -> "Hook kill shadows", 15, TextureFormat.RGBA8, SIZE, SIZE, 1, 1);
            shadowView = dev.createTextureView(shadow);
        }
        if (copy == null || copy.getWidth(0) != w || copy.getHeight(0) != h) {
            if (copy != null) {
                copyView.close();
                copy.close();
            }
            copy = dev.createTexture(() -> "Hook kill picture", 15, TextureFormat.RGBA8, w, h, 1, 1);
            copyView = dev.createTextureView(copy);
        }
        Vector3f side = new Vector3f(0f, 1f, 0f).cross(SUN).normalize(), up = new Vector3f(SUN).cross(side);
        float r = 1f / REACH, d = 1f / 14f;
        Matrix4f s = new Matrix4f(side.x * r, up.x * r, SUN.x * d, 0f, side.y * r, up.y * r, SUN.y * d, 0f, side.z * r, up.z * r, SUN.z * d, 0f,
            -(side.x * x + side.y * y + side.z * z) * r, -(up.x * x + up.y * y + up.z * z) * r, -(SUN.x * x + SUN.y * y + SUN.z * z) * d, 1f);
        lamps.sort((a, b) -> Float.compare(b[7], a[7]));
        int n = Math.min(LAMPS, lamps.size());
        data.clear();
        new Matrix4f(proj).mul(view).invert().get(0, data);
        s.get(64, data);
        put(128, bright, n, shocks.size(), dark);
        put(144, w, h, y + 2.6f, 0f);
        put(160, SUN.x, SUN.y, SUN.z, 0f);
        put(176, view.m00(), view.m10(), view.m20(), 0f);
        put(192, view.m01(), view.m11(), view.m21(), 0f);
        for (int i = 0; i < n; i++) {
            float[] l = lamps.get(i);
            put(208 + i * 32, l[0], l[1], l[2], l[3]);
            put(224 + i * 32, l[4], l[5], l[6], 0f);
        }
        for (int i = 0; i < shocks.size(); i++) {
            float[] l = shocks.get(i);
            put(208 + 32 * LAMPS + i * 32, l[0], l[1], l[2], l[3]);
            put(224 + 32 * LAMPS + i * 32, l[4], l[5], 0f, 0f);
        }
        data.position(0);
        data.limit(BYTES);
        dev.createCommandEncoder().writeToBuffer(ubo.slice(), data);
        return dev.createCommandEncoder().createRenderPass(() -> "Hook kill shadows", shadowView, OptionalInt.of(0));
    }

    /** The same shadow picture again, without wiping it. */
    RenderPass more() {
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Hook kill shadows", shadowView, OptionalInt.empty());
    }

    GpuBuffer ubo() {
        return ubo;
    }

    /** Puts shadows, light and bent air over the picture of the world. */
    void apply(class_276 target) {
        GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.method_71639();
        var enc = RenderSystem.getDevice().createCommandEncoder();
        enc.copyTextureToTexture(color.texture(), copy, 0, 0, 0, 0, 0, copy.getWidth(0), copy.getHeight(0));
        try (RenderPass pass = enc.createRenderPass(() -> "Hook kill world", color, OptionalInt.empty())) {
            pass.setPipeline(PASS);
            pass.setUniform("KillWorld", ubo);
            pass.bindTexture("ColorSampler", copyView, RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR));
            pass.bindTexture("DepthSampler", target.method_71640(), RenderSystem.getSamplerCache().method_75294(FilterMode.NEAREST));
            pass.bindTexture("ShadowSampler", shadowView, RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
    }

    /** Something this PC cannot do: the scenes go on without it. */
    void fail(Throwable t) {
        broken = true;
        System.err.println("Hook: kill animation shadows switched off: " + t);
        t.printStackTrace();
    }

    private void put(int at, float a, float b, float c, float d) {
        data.putFloat(at, a).putFloat(at + 4, b).putFloat(at + 8, c).putFloat(at + 12, d);
    }
}
