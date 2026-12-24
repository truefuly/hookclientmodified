package hook.utils;

/** How see-through a picture of an item or a figure is. The game itself always draws them solid. */
public interface GuiFade {
    /** What is put into the picture list right now gets this; the menu sets it around its own calls only. */
    float[] NOW = {1.0f};

    float hook$fade();

    static float of(Object state) {
        if (state instanceof net.minecraft.class_11528 big) state = big.comp_4401();
        return state instanceof GuiFade f ? f.hook$fade() : 1.0f;
    }

    /** The colour for a picture whose own colours are already multiplied with its transparency. */
    static int tint(int color, Object state) {
        float f = of(state);
        if (f >= 0.999f) return color;
        int v = Math.max(0, Math.min(255, Math.round(f * 255.0f)));
        return v << 24 | v << 16 | v << 8 | v;
    }
}
