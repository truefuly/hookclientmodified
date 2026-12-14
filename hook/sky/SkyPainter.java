package hook.sky;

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
import hook.halloween.HalloweenSky;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.class_1044;
import net.minecraft.class_10789;
import net.minecraft.class_12289;
import net.minecraft.class_276;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;

/** Paints a {@link SkyLook} behind the world, or into a small picture for the menu. */
public final class SkyPainter {
    private static final class_2960 SOFT_ID = class_2960.method_60655("hook", "core/sky_soft"), SHARP_ID = class_2960.method_60655("hook", "core/sky_sharp");
    private static final class_12289 SOURCES = (id, type) -> type == ShaderType.VERTEX ? (SOFT_ID.equals(id) || SHARP_ID.equals(id) ? SkyShader.VSH : null) : SOFT_ID.equals(id) ? SkyShader.SOFT : SHARP_ID.equals(id) ? SkyShader.SHARP : null;
    private static final RenderPipeline SOFT = pipeline("sky_soft", SOFT_ID, false), SHARP = pipeline("sky_sharp", SHARP_ID, true);
    private static final int BYTES = 256;

    private static RenderPipeline pipeline(String name, class_2960 shader, boolean sampler) {
        RenderPipeline.Builder b = RenderPipeline.builder(new RenderPipeline.Snippet[0]).withLocation(class_2960.method_60655("hook", "pipeline/" + name)).withVertexShader(shader).withFragmentShader(shader)
            .withUniform("SkyData", class_10789.field_60031).withoutBlend().withDepthWrite(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withCull(false)
            .withVertexFormat(class_290.field_60033, VertexFormat.class_5596.field_27379);
        if (sampler) b.withSampler("SoftSampler");
        return b.build();
    }

    private static boolean broken;
    private static GpuBuffer ubo;
    private static ByteBuffer data;
    /** Seconds; drives clouds, stars and northern lights. */
    private static final long START = System.nanoTime();

    private static final class Soft {
        GpuTexture tex;
        GpuTextureView view;
        int w, h;

        GpuTextureView at(int w, int h) {
            if (view != null && this.w == w && this.h == h) return view;
            close();
            tex = RenderSystem.getDevice().createTexture(() -> "Hook sky", 13, TextureFormat.RGBA8, w, h, 1, 1);
            view = RenderSystem.getDevice().createTextureView(tex);
            this.w = w;
            this.h = h;
            return view;
        }

        void close() {
            if (view != null) view.close();
            if (tex != null) tex.close();
            view = null;
            tex = null;
        }
    }

    private static final Soft worldSoft = new Soft(), smallSoft = new Soft();

    private SkyPainter() {
    }

    static float seconds() {
        return (float) ((System.nanoTime() - START) / 1.0e9 % 86400.0);
    }

    static boolean ready() {
        if (broken) return false;
        try {
            if (RenderSystem.getDevice().precompilePipeline(SOFT, SOURCES).isValid() && RenderSystem.getDevice().precompilePipeline(SHARP, SOURCES).isValid()) return true;
        } catch (Throwable t) {
            System.err.println("Hook: custom sky shader: " + t);
        }
        broken = true;
        System.err.println("Hook: the custom sky does not work on this graphics card");
        return false;
    }

    /** The sky of the world; false = the normal one shall be drawn. */
    static boolean world(float[] look, float turn) {
        if (!HalloweenSky.hasMatrices() || !ready()) return false;
        try {
            class_276 target = class_310.method_1551().method_1522();
            GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.method_71639();
            Matrix4f proj = HalloweenSky.projection();
            // only the direction counts, so the bobbing of the camera must not shift the picture
            Matrix4f view = new Matrix4f(HalloweenSky.view()).setTranslation(0f, 0f, 0f);
            paint(look, turn, new Matrix4f(proj).mul(view).invert(), target.field_1482, target.field_1481, (float) (2.0 * Math.atan(1.0 / Math.abs(proj.m11())) / Math.max(1, target.field_1481)), color, worldSoft, 3, false);
            return true;
        } catch (Throwable t) {
            broken = true;
            System.err.println("Hook: custom sky switched off: " + t);
            t.printStackTrace();
            return false;
        }
    }

    private static void paint(float[] v, float turn, Matrix4f inv, int w, int h, float pixel, GpuTextureView out, Soft soft, int smaller, boolean flip) {
        var dev = RenderSystem.getDevice();
        if (ubo == null) {
            ubo = dev.createBuffer(() -> "Hook sky numbers", 136, (long) BYTES);
            data = BufferUtils.createByteBuffer(BYTES);
        }
        GpuTextureView half = soft.at(Math.max(8, w / smaller), Math.max(8, h / smaller));
        for (int pass = 0; pass < 2; pass++) {
            boolean sharp = pass == 1;
            data.clear();
            inv.get(0, data);
            for (int i = 0; i < 44; i++) data.putFloat(64 + i * 4, v[i]);
            data.putFloat(240, flip && sharp ? 1f : 0f).putFloat(244, seconds()).putFloat(248, pixel).putFloat(252, turn);
            if (flip && !sharp) data.putFloat(240, 1f);
            data.position(0).limit(BYTES);
            dev.createCommandEncoder().writeToBuffer(ubo.slice(), data);
            try (RenderPass p = dev.createCommandEncoder().createRenderPass(() -> "Hook sky", sharp ? out : half, OptionalInt.empty())) {
                p.setPipeline(sharp ? SHARP : SOFT);
                p.setUniform("SkyData", ubo);
                if (sharp) p.bindTexture("SoftSampler", half, RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR));
                p.draw(0, 3);
            }
        }
    }

    // ------------------------------------------------------------------ pictures for the menu

    private static final class Picture extends class_1044 {
        final class_2960 id;
        final int w, h;
        int look;
        boolean painted;

        Picture(String name, int w, int h) {
            this.id = class_2960.method_60655("hook", "sky/" + name);
            this.w = w;
            this.h = h;
            this.field_56974 = RenderSystem.getDevice().createTexture(() -> "Hook sky " + name, 13, TextureFormat.RGBA8, w, h, 1, 1);
            this.field_60597 = RenderSystem.getDevice().createTextureView(this.field_56974);
            this.field_63613 = RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR);
            class_310.method_1551().method_1531().method_4616(this.id, this);
        }
    }

    private static final Map<String, Picture> PICTURES = new HashMap<>();

    /** Looks in this direction (degrees) with this opening angle; moving pictures get painted again every time. */
    public static class_2960 picture(String name, float[] look, int w, int h, float yaw, float pitch, float fov, boolean moving) {
        if (!ready()) return null;
        try {
            Picture p = PICTURES.get(name);
            if (p == null) PICTURES.put(name, p = new Picture(name, w, h));
            int hash = java.util.Arrays.hashCode(look) * 31 + Float.hashCode(yaw) + Float.hashCode(pitch) * 7;
            if (p.painted && !moving && hash == p.look) return p.id;
            p.look = hash;
            p.painted = true;
            float f = (float) Math.toRadians(fov);
            paint(look, 0f, new Matrix4f().perspective(f, p.w / (float) p.h, 0.05f, 100f).rotateX((float) Math.toRadians(-pitch)).rotateY((float) Math.toRadians(yaw)).invert(), p.w, p.h, f / p.h * 0.8f, p.method_71659(), smallSoft, 2, true);
            return p.id;
        } catch (Throwable t) {
            broken = true;
            System.err.println("Hook: custom sky pictures switched off: " + t);
            return null;
        }
    }

    // ------------------------------------------------------------------ colours for the world

    /** Colour of the sky at the horizon in a direction, the same way the shader mixes it (for the fog). */
    static int horizon(float[] v, float x, float z) {
        float l = (float) Math.sqrt(x * x + z * z) + 1e-5f, sd = (x * v[16] + z * v[18]) / l, open = (float) Math.acos(Math.max(-1f, Math.min(1f, sd))), away = Math.max(open - v[19], 0f);
        float g = 0.52f * (float) Math.exp(-open * open * 1.5f) + 0.34f * (float) Math.exp(-away * 3.6f) + 0.30f * (float) Math.exp(-away * 13f);
        if (v[23] < 0.5f) g *= 0.55f;
        int out = 0;
        for (int i = 0; i < 3; i++) {
            float c = 1f - (1f - v[8 + i]) * (1f - Math.min(0.96f, v[12 + i] * g * v[15]));
            out = out << 8 | Math.round(Math.max(0f, Math.min(1f, c)) * 255f);
        }
        return out;
    }

    static void close() {
        worldSoft.close();
        smallSoft.close();
    }
}
