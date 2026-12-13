package hook.feature;

import net.minecraft.class_2338;
import net.minecraft.class_2680;
import net.minecraft.class_310;
import net.minecraft.class_3218;

/** Puts the whole placed schematic into a singleplayer creative world at once, spread over ticks so the game keeps running. */
final class SbPaste {
    private static SbSchematic job;
    private static int at;
    private static volatile boolean busy;

    private SbPaste() {
    }

    static boolean possible() {
        class_310 mc = class_310.method_1551();
        return mc.method_1576() != null && mc.field_1724 != null && mc.field_1724.method_68878() && SbSchematic.current() != null;
    }

    static boolean running() {
        return job != null;
    }

    static void start() {
        if (!possible()) return;
        job = SbSchematic.current();
        at = 0;
    }

    static void tick() {
        SbSchematic s = job;
        class_310 mc = class_310.method_1551();
        if (s == null || busy) return;
        if (!possible()) {
            job = null;
            return;
        }
        class_3218 w = mc.method_1576().method_3847(mc.field_1687.method_27983());
        int from = at, to = Math.min(s.data.cells.length, at + 60_000);
        busy = true;
        mc.method_1576().execute(() -> {
            try {
                SbSchematic.Data d = s.data;
                for (int i = from; i < to; i++) {
                    if (d.cells[i] == 0) continue;
                    class_2680 st = d.palette[d.cells[i]];
                    int x = i % d.sx, z = i / d.sx % d.sz, y = i / d.sx / d.sz;
                    // no neighbour updates: doors, rails and redstone stay exactly as in the schematic
                    if (s.shows(s.y + y)) w.method_8652(new class_2338(s.x + x, s.y + y, s.z + z), st, 2 | 16);
                }
            } finally {
                busy = false;
            }
        });
        at = to;
        if (at >= s.data.cells.length) job = null;
    }
}
