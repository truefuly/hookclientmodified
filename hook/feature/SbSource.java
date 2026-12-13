package hook.feature;

import net.minecraft.class_1922;
import net.minecraft.class_2338;
import net.minecraft.class_2680;

/**
 * Where the Schematic Builder gets its schematic from: the one placed with HookVisuals' own schematic screen, or else
 * the placement loaded in Litematica.
 */
final class SbSource {
    private SbSource() {
    }

    static boolean litematica() {
        return SbLitematica.available();
    }

    static Object placement(double px, double py, double pz) {
        SbSchematic own = SbSchematic.current();
        return own != null ? own : SbLitematica.placement(px, py, pz);
    }

    static String name(Object p) {
        return p instanceof SbSchematic s ? s.data.name : SbLitematica.name(p);
    }

    static int[] box(Object p) {
        return p instanceof SbSchematic s ? s.box() : SbLitematica.box(p);
    }

    static String signature(Object p) {
        return p instanceof SbSchematic s ? s.signature() : SbLitematica.signature(p);
    }

    static int totalBlocks(Object p) {
        return p instanceof SbSchematic s ? s.data.blocks : SbLitematica.totalBlocks(p);
    }

    static class_1922 world() {
        SbSchematic own = SbSchematic.current();
        return own != null ? own : SbLitematica.world();
    }

    static boolean loaded(class_1922 w, int cx, int cz) {
        return w instanceof SbSchematic || w instanceof net.minecraft.class_1937 l && SbLitematica.loaded(l, cx, cz);
    }

    static Object layerRange() {
        SbSchematic own = SbSchematic.current();
        return own != null ? own.layers > 0 ? own : null : SbLitematica.layerRange();
    }

    static boolean inLayers(Object range, int x, int y, int z) {
        return range instanceof SbSchematic s ? s.shows(y) : SbLitematica.inLayers(range, x, y, z);
    }

    static String layerKey() {
        SbSchematic own = SbSchematic.current();
        return own != null ? "own" + own.layers : SbLitematica.layerKey();
    }

    static class_2680 target(class_1922 w, class_2338 pos) {
        return w.method_8320(pos);
    }
}
