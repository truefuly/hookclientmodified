package hook.feature;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import hook.event.EventListener;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import java.awt.Color;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.class_1044;
import net.minecraft.class_11286;
import net.minecraft.class_1792;
import net.minecraft.class_2338;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_276;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_4184;
import net.minecraft.class_4587;
import net.minecraft.class_6367;
import net.minecraft.class_638;
import net.minecraft.class_746;
import org.joml.Matrix4f;

/**
 * The hologram of HookVisuals' own schematic: missing blocks as see-through textured blocks, wrong ones boxed in red.
 * Compares the schematic with the world a little every tick and only rebuilds the parts that changed.
 */
public final class SbGhost {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Hook schematic hologram");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    /** One 16x16x16 part. */
    private static final class Part {
        final int bx, by, bz;
        final SbMesh mesh = new SbMesh();
        long[] mask = new long[64];
        List<class_2338> wrong = List.of();
        Map<class_1792, Integer> placed = Map.of();
        int missing;
        boolean scanned, dirty, building, gone;

        Part(int bx, int by, int bz) {
            this.bx = bx;
            this.by = by;
            this.bz = bz;
        }
    }

    private record Ready(Part part, ByteBuffer data) {
    }

    private static final ConcurrentLinkedQueue<Ready> READY = new ConcurrentLinkedQueue<>();
    private static List<Part> parts = List.of();
    private static SbSchematic shown;
    private static int next, nextNear, missing, wrong;

    static int missing() {
        return missing;
    }

    static int wrong() {
        return wrong;
    }

    /** Blocks of the placed schematic that already stand in the world, as items (only parts you were near). */
    static Map<class_1792, Integer> placedItems() {
        Map<class_1792, Integer> m = new HashMap<>();
        for (Part p : parts) p.placed.forEach((k, v) -> m.merge(k, v, Integer::sum));
        return m;
    }

    private static List<Part> split(SbSchematic s) {
        List<Part> out = new ArrayList<>();
        SbSchematic.Data d = s.data;
        for (int y = 0; y < d.sy; y += 16) for (int z = 0; z < d.sz; z += 16) for (int x = 0; x < d.sx; x += 16) {
            boolean any = false;
            for (int ly = y; ly < Math.min(y + 16, d.sy) && !any; ly++) for (int lz = z; lz < Math.min(z + 16, d.sz) && !any; lz++) for (int lx = x; lx < Math.min(x + 16, d.sx); lx++)
                if (d.cells[(ly * d.sz + lz) * d.sx + lx] != 0) { any = true; break; }
            if (any) out.add(new Part(x, y, z));
        }
        return out;
    }

    private static void drop(List<Part> list) {
        for (Part p : list) {
            p.gone = true;
            p.mesh.close();
        }
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_310 mc = class_310.method_1551();
        class_638 w = mc.field_1687;
        class_746 pl = mc.field_1724;
        if (w == null || pl == null) return;
        SbSchematic.worldTick(SchematicBuilderModule.worldId());
        SbPaste.tick();
        SbSchematic s = SbSchematic.current();
        if (s != shown) {
            if (s == null) {
                drop(parts);
                parts = List.of();
                missing = wrong = 0;
            } else if (shown == null || shown.data != s.data) {
                drop(parts);
                parts = split(s);
            } else if (shown.layers != s.layers) for (Part p : parts) p.dirty = true; // moved only: the old picture stays until it is compared again
            shown = s;
            next = nextNear = 0;
        }
        if (s == null || parts.isEmpty()) return;
        long end = hook.utils.Perf.deadline(1.0);
        int px = (int) Math.floor(pl.method_23317()), py = (int) Math.floor(pl.method_23318()), pz = (int) Math.floor(pl.method_23321()), n = parts.size();
        // parts close to you every few ticks, the others one after another
        for (int tries = 0; tries < n && System.nanoTime() < end; tries++) {
            Part p = parts.get(nextNear = (nextNear + 1) % n);
            if (Math.abs(s.x + p.bx + 8 - px) < 24 && Math.abs(s.y + p.by + 8 - py) < 24 && Math.abs(s.z + p.bz + 8 - pz) < 24) {
                scan(w, s, p);
                break;
            }
        }
        for (int tries = 0; tries < n && System.nanoTime() < end; tries++) scan(w, s, parts.get(next = (next + 1) % n));
        int m = 0, bad = 0;
        for (Part p : parts) {
            m += p.missing;
            bad += p.wrong.size();
        }
        missing = m;
        wrong = bad;
        build(s, parts, px - s.x, py - s.y, pz - s.z);
    }

    private static void scan(class_638 w, SbSchematic s, Part p) {
        int x0 = s.x + p.bx, y0 = s.y + p.by, z0 = s.z + p.bz;
        for (int cx = x0 >> 4; cx <= x0 + 15 >> 4; cx++) for (int cz = z0 >> 4; cz <= z0 + 15 >> 4; cz++) if (!w.method_2935().method_12123(cx, cz)) return;
        SbSchematic.Data d = s.data;
        long[] mask = new long[64];
        List<class_2338> bad = new ArrayList<>();
        Map<class_1792, Integer> placed = new HashMap<>();
        class_2338.class_2339 at = new class_2338.class_2339();
        int missing = 0;
        for (int ly = 0; ly < 16 && p.by + ly < d.sy; ly++) {
            if (!s.shows(y0 + ly)) break;
            for (int lz = 0; lz < 16 && p.bz + lz < d.sz; lz++) for (int lx = 0; lx < 16 && p.bx + lx < d.sx; lx++) {
                char c = d.cells[((p.by + ly) * d.sz + p.bz + lz) * d.sx + p.bx + lx];
                if (c == 0) continue;
                class_2680 want = d.palette[c], have = w.method_8320(at.method_10103(x0 + lx, y0 + ly, z0 + lz));
                if (want == have || SbWorld.matches(want, have)) {
                    SbSchematic.addItems(placed, want, 1);
                    continue;
                }
                if (have.method_26215() || have.method_45474()) {
                    int i = ly << 8 | lz << 4 | lx;
                    mask[i >> 6] |= 1L << (i & 63);
                    missing++;
                } else if (bad.size() < 200) bad.add(at.method_10062());
            }
        }
        if (!p.scanned || !Arrays.equals(mask, p.mask)) p.dirty = true;
        p.scanned = true;
        p.mask = mask;
        p.wrong = bad;
        p.placed = placed;
        p.missing = missing;
    }

    /** Sends changed parts to the worker, the closest first, a few at a time. */
    private static void build(SbSchematic s, List<Part> list, int x, int y, int z) {
        if (RUNNING.get() >= 4) return;
        List<Part> todo = new ArrayList<>();
        for (Part p : list) if (p.dirty && p.scanned && !p.building) todo.add(p);
        if (todo.isEmpty()) return;
        todo.sort(java.util.Comparator.comparingDouble(p -> Math.pow(p.bx + 8 - x, 2) + Math.pow(p.by + 8 - y, 2) + Math.pow(p.bz + 8 - z, 2)));
        for (Part p : todo) {
            if (RUNNING.get() >= 4) return;
            p.dirty = false;
            p.building = true;
            long[] mask = p.mask;
            RUNNING.incrementAndGet();
            WORKER.execute(() -> {
                ByteBuffer b = null;
                try {
                    if (!p.gone) b = SbMesh.build(s, p.bx, p.by, p.bz, mask);
                } catch (Throwable t) {
                    if (System.getProperty("hook.carttest") != null) t.printStackTrace();
                } finally {
                    RUNNING.decrementAndGet();
                    READY.add(new Ready(p, b));
                }
            });
        }
    }

    private static final AtomicInteger RUNNING = new AtomicInteger();

    /** Finished parts go to the graphics card, a few per frame. */
    private static void upload() {
        for (int i = 0; i < 4; i++) {
            Ready r = READY.poll();
            if (r == null) return;
            r.part.building = false;
            if (r.part.gone || r.data == null) continue;
            r.part.mesh.upload(r.data);
        }
    }

    @EventListener
    public void onRender3D(Render3DEvent event) {
        upload();
        SbSchematic s = shown;
        SchematicBuilderModule m = SchematicBuilderModule.instance;
        class_310 mc = class_310.method_1551();
        if (s == null || m == null || !m.hologram() || mc.field_1687 == null) return;
        class_4184 camera = hook.utils.RenderUtils.getCamera();
        if (camera == null || !camera.method_19332()) return;
        class_243 cam = camera.method_71156();
        class_4587 pose = event.matrixStack;
        pose.method_22903();
        try {
            hook.utils.RenderUtils.applyCameraTransform(pose, camera);
            Matrix4f base = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.method_23760().method_23761());
            double range = m.hologramRange();
            List<SbMesh> list = new ArrayList<>();
            List<Matrix4f> mats = new ArrayList<>();
            BaseFinder.Draw d = new BaseFinder.Draw();
            Color red = new Color(255, 70, 70, 230);
            int boxes = 0;
            for (Part p : parts) {
                double x = s.x + p.bx - cam.field_1352, y = s.y + p.by - cam.field_1351, z = s.z + p.bz - cam.field_1350;
                double far = Math.sqrt((x + 8) * (x + 8) + (y + 8) * (y + 8) + (z + 8) * (z + 8));
                if (far > range + 14) continue;
                for (class_2338 b : p.wrong) if (boxes++ < 400) d.block(b, red, 50);
                if (p.mesh.indices == 0) continue;
                Matrix4f mat = new Matrix4f(base).translate((float) x, (float) y, (float) z);
                // completely behind you
                if (far > 16 && mat.m02() * 8 + mat.m12() * 8 + mat.m22() * 8 + mat.m32() > 14) continue;
                list.add(p.mesh);
                mats.add(mat);
            }
            SbMesh.draw(list, mats, m.hologramAlpha(), mc.method_1522(), false, null);
            // the outer box, so you always see where it will stand
            if (m.hologramBox()) {
                int[] b = s.box();
                d.box(b[0], b[1], b[2], b[3] + 1, (s.layers > 0 ? b[1] + s.layers : b[4] + 1), b[5] + 1, new Color(90, 200, 255, 200), 0);
            }
            d.render(event, false);
        } catch (Throwable t) {
            if (System.getProperty("hook.carttest") != null && errors++ < 3) t.printStackTrace();
        } finally {
            pose.method_22909();
        }
    }

    @EventListener
    public void onKey(hook.event.events.KeyEvent e) {
        class_310 mc = class_310.method_1551();
        SchematicBuilderModule m = SchematicBuilderModule.instance;
        if (e.mode == 1 && mc.field_1755 == null && mc.field_1687 != null && m != null && m.screenKey() > 0 && e.key == m.screenKey()) mc.execute(SchematicScreen::open);
    }

    private static int errors;

    // ================================================================== preview in the schematic screen

    /** A turnable 3D picture of a whole schematic, drawn into its own texture. */
    static final class Preview {
        private static final class_2960 ID = class_2960.method_60655("hook", "schematic_preview");
        private static class_11286 projection;
        private final SbSchematic s;
        private final List<Part> all;
        private class_6367 target;
        private Object texOf;

        private static final class Tex extends class_1044 {
            void set(class_276 t) {
                this.field_56974 = t.method_30277();
                this.field_60597 = t.method_71639();
                this.field_63613 = RenderSystem.getSamplerCache().method_75294(com.mojang.blaze3d.textures.FilterMode.LINEAR);
            }

            @Override
            public void close() {
                // belongs to the render target
            }
        }

        Preview(SbSchematic.Data d) {
            this.s = SbSchematic.at(d, "", 0, 0, 0, 0, 0, 0);
            this.all = split(this.s);
            for (Part p : this.all) {
                for (int i = 0; i < 4096; i++) if (!d.at(p.bx + (i & 15), p.by + (i >> 8), p.bz + (i >> 4 & 15)).method_26215()) p.mask[i >> 6] |= 1L << (i & 63);
                p.scanned = p.dirty = true;
            }
        }

        int percent() {
            int n = 0;
            for (Part p : this.all) if (!p.dirty && !p.building) n++;
            return this.all.isEmpty() ? 100 : n * 100 / this.all.size();
        }

        /** Draws the picture at w x h pixels; returns its texture. */
        class_2960 render(int w, int h, float yaw, float pitch, float zoom) {
            upload();
            SbSchematic.Data d = this.s.data;
            build(this.s, this.all, d.sx / 2, d.sy, d.sz / 2);
            class_310 mc = class_310.method_1551();
            if (this.target == null) this.target = new class_6367("Hook schematic preview", w, h, true);
            else if (this.target.field_1482 != w || this.target.field_1481 != h) this.target.method_1234(w, h);
            if (this.texOf != this.target.method_71639()) {
                this.texOf = this.target.method_71639();
                Tex tex = new Tex();
                tex.set(this.target);
                mc.method_1531().method_4616(ID, tex);
            }
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(this.target.method_30277(), 0, this.target.method_30278(), 1.0);
            if (projection == null) projection = new class_11286("hook schematic preview");
            double size = Math.sqrt((double) d.sx * d.sx + (double) d.sy * d.sy + (double) d.sz * d.sz);
            float fov = (float) Math.toRadians(34), dist = (float) (size * 0.5 / Math.sin(fov / 2) * 0.92 / zoom);
            Matrix4f proj = new Matrix4f().setPerspective(fov, (float) w / h, Math.max(0.1f, dist - (float) size), dist + (float) size, false);
            GpuBufferSlice slice = projection.method_71123(proj);
            Matrix4f base = new Matrix4f().translate(0, 0, -dist).rotateX(pitch).rotateY(yaw).translate(-d.sx / 2.0f, -d.sy / 2.0f, -d.sz / 2.0f);
            List<SbMesh> list = new ArrayList<>();
            List<Matrix4f> mats = new ArrayList<>();
            for (Part p : this.all) {
                if (p.mesh.indices == 0) continue;
                list.add(p.mesh);
                mats.add(new Matrix4f(base).translate(p.bx, p.by, p.bz));
            }
            SbMesh.draw(list, mats, 1.0f, this.target, true, slice);
            return ID;
        }

        void close() {
            drop(this.all);
            if (this.target != null) this.target.method_1238();
            this.target = null;
        }
    }
}
