package hook.utils;

import net.minecraft.class_310;

/**
 * Keeps background work (chunk scans and similar) from eating frames on slow PCs: the time a module may spend per
 * tick shrinks when the game already runs at a low frame rate, and grows back on a fast PC.
 */
public final class Perf {
    private Perf() {
    }

    /**
     * Deadline (System.nanoTime) for work that may take up to {@code maxMs} per tick on a fast PC. At 120+ FPS the full
     * time is used, at 60 FPS about half, below 30 FPS only {@code 0.75} ms, so a weak PC keeps its frames and the
     * scan just takes a little longer.
     */
    public static long deadline(double maxMs) {
        int fps = 120;
        try {
            fps = class_310.method_1551().method_47599();
        } catch (Throwable ignored) {
        }
        double ms = Math.max(0.75, Math.min(maxMs, maxMs * fps / 120.0));
        return System.nanoTime() + (long) (ms * 1_000_000.0);
    }
}
