package hook.killfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.class_1011;
import net.minecraft.class_10789;
import net.minecraft.class_12137;
import net.minecraft.class_2960;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;

/**
 * Draws the detailed models like a photo studio would light them: under the sun, mirroring a real sky and lit by the
 * lamps of the scene. The models wait on the graphics card, every frame only their places are sent.
 */
final class Studio {
    private static final int ROOM = 512, DRAWS = 384, LAMPS = 8, ROWS = 512, ROWROOM = ROWS * 16, CROWDS = 72;
    /** What a draw is: solid, see-through glass, glowing spirit. */
    static final int SOLID = 0, GLASS = 1, GHOST = 2;
    /** Only the depth of the spirits, so their far side does not shine through. */
    private static final int VEIL = 3;

    private static final VertexFormat FORMAT = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR).add("UV0", VertexFormatElement.UV0)
        .add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2).build();
    private static final RenderPipeline[][] LOOKS = new RenderPipeline[4][3];
    private static final RenderPipeline[] CASTER = new RenderPipeline[3];

    static {
        for (int i = 0; i < 3; i++) {
            LOOKS[SOLID][i] = look("solid", i).withoutBlend().withDepthWrite(true).build();
            LOOKS[GLASS][i] = look("glass", i).withBlend(BlendFunction.TRANSLUCENT).withDepthWrite(false).build();
            LOOKS[GHOST][i] = look("ghost", i).withBlend(BlendFunction.TRANSLUCENT).withDepthWrite(false).build();
            LOOKS[VEIL][i] = look("veil", i).withoutBlend().withColorWrite(false).withDepthWrite(true).build();
            CASTER[i] = base("cast", i, StudioShader.CAST[i]).withUniform("KillWorld", class_10789.field_60031).withoutBlend().withDepthWrite(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build();
        }
    }

    private static RenderPipeline.Builder look(String name, int way) {
        return base(name, way, StudioShader.LOOK[way]).withSampler("SkySampler").withSampler("ColorMap").withSampler("BumpMap").withSampler("SurfaceMap").withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST);
    }

    private static RenderPipeline.Builder base(String name, int way, class_2960 shader) {
        RenderPipeline.Builder b = RenderPipeline.builder(new RenderPipeline.Snippet[0]).withLocation(class_2960.method_60655("hook", "pipeline/killfx_studio_" + name + way)).withVertexShader(shader).withFragmentShader(shader)
            .withUniform("Projection", class_10789.field_60031).withUniform("KillFx", class_10789.field_60031).withUniform("KillModel", class_10789.field_60031).withCull(false).withVertexFormat(FORMAT, VertexFormat.class_5596.field_27379);
        return way == StudioShader.STILL ? b : b.withUniform("KillRows", class_10789.field_60031);
    }

    // ------------------------------------------------------------------ files

    private static final Map<String, Model> MODELS = new LinkedHashMap<>();
    private static volatile boolean read;
    private static volatile class_1011 skyFile;
    private static GpuTextureView skyView, blankView;

    static {
        for (String s : new String[]{"rocket", "pad", "moon", "space", "donkey", "party", "debris", "temple", "monk", "dragon", "grave", "hats"}) MODELS.put(s, new Model(s, s.equals("moon")));
    }

    static Model.Part part(String model, String part) {
        return MODELS.get(model).part(part);
    }

    static Model model(String name) {
        return MODELS.get(name);
    }

    /** Runs in the background. */
    static void load() throws Exception {
        try (InputStream in = Studio.class.getResourceAsStream("/assets/hook/killfx/sky.png")) {
            skyFile = class_1011.method_4309(in);
        }
        for (Model m : MODELS.values()) m.read();
        read = true;
    }

    /** Moves the models to the graphics card bit by bit; true when all are there. */
    static boolean ready() {
        if (!read) return false;
        for (Model m : MODELS.values()) if (!m.uploaded()) {
            m.upload();
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ one frame

    private record Draw(Model.Part part, int way, int look, int at, int rows, int copies) {
    }

    /** How a model looks. */
    static final class Style {
        /** Colour over everything. */
        int tint = 0xFFFFFF;
        /** Brightness of its own lamps and screens, and how solid it is. */
        float glow = 3f, alpha = 1f, time;
        /** Point that got hit and how far around it (x y z reach, model space), and where the metal goes. */
        final float[] dent = new float[4], push = new float[3];

        /** Colours only the parts of the model that are made to be dyed. */
        boolean dye;

        Style dye() {
            dye = true;
            return this;
        }

        Style glow(float g) {
            glow = g;
            return this;
        }

        Style tint(int rgb) {
            tint = rgb;
            return this;
        }
    }

    private final ByteBuffer data = BufferUtils.createByteBuffer(ROOM * DRAWS), rowData = BufferUtils.createByteBuffer(ROWROOM * CROWDS);
    private GpuBuffer ubo, rowUbo;
    private final List<Draw> draws = new ArrayList<>();
    /** Lamps of the scene each draw belongs to; sent when the frame is complete. */
    private final List<List<float[]>> lamps = new ArrayList<>();
    private final Matrix3f turn = new Matrix3f();
    private int rows;
    private boolean checked;

    void begin() {
        draws.clear();
        lamps.clear();
        rows = 0;
        if (checked) return;
        for (int i = 0; i < 3; i++) {
            for (int l = 0; l < 4; l++) if (!Fx.compiled(LOOKS[l][i], StudioShader.SOURCES)) throw new IllegalStateException("model shader " + l + i + " does not compile");
            if (!Fx.compiled(CASTER[i], StudioShader.SOURCES)) throw new IllegalStateException("model shadow shader " + i + " does not compile");
        }
        checked = true;
    }

    void add(Fx f, Model.Part part, Style s, int look, List<float[]> copies, float[] bones, List<float[]> lights) {
        if (draws.size() >= DRAWS) return;
        if (copies != null) {
            for (int from = 0; from < copies.size(); from += ROWS / 4) {
                if (rows >= CROWDS || draws.size() >= DRAWS) return;
                int c = Math.min(ROWS / 4, copies.size() - from);
                for (int i = 0; i < c; i++) for (int k = 0; k < 16; k++) rowData.putFloat(rows * ROWROOM + i * 64 + k * 4, copies.get(from + i)[k]);
                push(f, part, s, look, StudioShader.MANY, rows++, c, lights);
            }
        } else if (bones != null) {
            if (rows >= CROWDS) return;
            for (int k = 0; k < bones.length; k++) rowData.putFloat(rows * ROWROOM + k * 4, bones[k]);
            push(f, part, s, look, StudioShader.BONES, rows++, 1, lights);
        } else push(f, part, s, look, StudioShader.STILL, 0, 1, lights);
    }

    private void push(Fx f, Model.Part part, Style s, int look, int way, int row, int copies, List<float[]> lights) {
        int at = draws.size() * ROOM;
        Matrix4f m = f.m;
        m.get(at, data);
        turn.set(m).invert().transpose();
        put(at + 64, turn.m00, turn.m01, turn.m02, 0f);
        put(at + 80, turn.m10, turn.m11, turn.m12, 0f);
        put(at + 96, turn.m20, turn.m21, turn.m22, 0f);
        put(at + 112, 0f, 0f, 0f, 1f);
        put(at + 128, lin(s.tint >> 16), lin(s.tint >> 8), lin(s.tint), f.flash);
        put(at + 144, 0.45f + 0.55f * f.bright, f.day, s.alpha, s.glow);
        put(at + 160, lin(f.land >> 16), lin(f.land >> 8), lin(f.land), 0.5f + 0.5f * f.day);
        put(at + 176, s.dent[0], s.dent[1], s.dent[2], s.dent[3]);
        put(at + 192, s.push[0], s.push[1], s.push[2], 0f);
        put(at + 208, look, part.model.textured() ? 1f : s.dye ? 2f : 0f, 0f, s.time);
        draws.add(new Draw(part, way, look, at, row, copies));
        lamps.add(lights);
    }

    private static float lin(int c) {
        return (float) Math.pow((c & 255) / 255f, 2.2);
    }

    private void put(int at, float a, float b, float c, float d) {
        data.putFloat(at, a).putFloat(at + 4, b).putFloat(at + 8, c).putFloat(at + 12, d);
    }

    boolean has(int look) {
        for (Draw d : draws) if (d.look == look) return true;
        return false;
    }

    /** Sends everything of this frame to the graphics card. */
    void upload() {
        if (draws.isEmpty()) return;
        var dev = RenderSystem.getDevice();
        if (ubo == null) {
            ubo = dev.createBuffer(() -> "Hook kill models", 136, (long) ROOM * DRAWS);
            rowUbo = dev.createBuffer(() -> "Hook kill crowds", 136, (long) ROWROOM * CROWDS);
        }
        if (skyView == null) {
            GpuTexture sky = dev.createTexture(() -> "Hook kill sky", 5, TextureFormat.RGBA8, skyFile.method_4307(), skyFile.method_4323(), 1, 1);
            dev.createCommandEncoder().writeToTexture(sky, skyFile);
            skyView = dev.createTextureView(sky);
            skyFile.close();
            skyFile = null;
            GpuTexture blank = dev.createTexture(() -> "Hook kill blank", 5, TextureFormat.RGBA8, 1, 1, 1, 1);
            dev.createCommandEncoder().writeToTexture(blank, BufferUtils.createByteBuffer(4).putInt(0, -1), class_1011.class_1012.field_4997, 0, 0, 0, 0, 1, 1);
            blankView = dev.createTextureView(blank);
        }
        for (int i = 0; i < draws.size(); i++) {
            int at = draws.get(i).at;
            // the lamps that matter most for this piece
            float x = data.getFloat(at + 48), y = data.getFloat(at + 52), z = data.getFloat(at + 56);
            List<float[]> all = lamps.get(i);
            if (all.size() > LAMPS) {
                all = new ArrayList<>(all);
                all.sort((a, b) -> Float.compare(worth(b, x, y, z), worth(a, x, y, z)));
            }
            int n = Math.min(LAMPS, all.size());
            data.putFloat(at + 216, n);
            for (int k = 0; k < n; k++) {
                float[] l = all.get(k);
                put(at + 224 + k * 32, l[0], l[1], l[2], l[6]);
                put(at + 240 + k * 32, l[3], l[4], l[5], 0f);
            }
        }
        data.position(0).limit(draws.size() * ROOM);
        dev.createCommandEncoder().writeToBuffer(ubo.slice(0, (long) draws.size() * ROOM), data);
        data.clear();
        if (rows > 0) {
            rowData.position(0).limit(rows * ROWROOM);
            dev.createCommandEncoder().writeToBuffer(rowUbo.slice(0, (long) rows * ROWROOM), rowData);
            rowData.clear();
        }
    }

    private static float worth(float[] l, float x, float y, float z) {
        float dx = l[0] - x, dy = l[1] - y, dz = l[2] - z;
        return (l[3] + l[4] + l[5]) * Math.max(0f, 1.4f - (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / l[6]);
    }

    void cast(RenderPass pass, GpuBuffer fx, GpuBuffer world) {
        for (int way = 0; way < 3; way++) {
            boolean first = true;
            for (Draw d : draws) if (d.way == way && d.look == SOLID) {
                if (first) {
                    pass.setPipeline(CASTER[way]);
                    RenderSystem.bindDefaultUniforms(pass);
                    pass.setUniform("KillFx", fx);
                    pass.setUniform("KillWorld", world);
                    first = false;
                }
                go(pass, d);
            }
        }
    }

    void draw(RenderPass pass, int look, GpuBuffer fx) {
        if (look == GHOST) paint(pass, GHOST, VEIL, fx);
        paint(pass, look, look, fx);
    }

    private void paint(RenderPass pass, int look, int pipe, GpuBuffer fx) {
        class_12137 smooth = RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR), fine = RenderSystem.getSamplerCache().method_75293(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, true);
        for (int way = 0; way < 3; way++) {
            Model last = null;
            for (Draw d : draws) if (d.way == way && d.look == look) {
                if (last == null) {
                    pass.setPipeline(LOOKS[pipe][way]);
                    RenderSystem.bindDefaultUniforms(pass);
                    pass.setUniform("KillFx", fx);
                    pass.bindTexture("SkySampler", skyView, smooth);
                }
                if (last != d.part.model) {
                    last = d.part.model;
                    pass.bindTexture("ColorMap", last.textured() ? last.maps[0] : blankView, fine);
                    pass.bindTexture("BumpMap", last.textured() ? last.maps[1] : blankView, fine);
                    pass.bindTexture("SurfaceMap", last.textured() ? last.maps[2] : blankView, fine);
                }
                go(pass, d);
            }
        }
    }

    private void go(RenderPass pass, Draw d) {
        pass.setUniform("KillModel", ubo.slice(d.at, ROOM));
        if (d.way != StudioShader.STILL) pass.setUniform("KillRows", rowUbo.slice((long) d.rows * ROWROOM, ROWROOM));
        pass.setVertexBuffer(0, d.part.model.vertices);
        pass.setIndexBuffer(d.part.model.indices, VertexFormat.class_5595.field_27373);
        pass.drawIndexed(0, d.part.first, d.part.count, d.copies);
    }
}
