package hook.killfx;

import net.minecraft.class_1101;
import net.minecraft.class_1113;
import net.minecraft.class_3414;
import net.minecraft.class_3419;
import net.minecraft.class_5819;

/** A sound of a scene. It fades away when the scene is over or no longer wants it, so nothing hums on afterwards. */
final class Noise extends class_1101 {
    private final Scene scene;
    final String name;
    private final float full;
    private float left = 1f;
    boolean quiet;

    Noise(Scene scene, String name, class_3414 sound, float vol, float pitch, double x, double y, double z) {
        super(sound, class_3419.field_15248, class_5819.method_43047());
        this.scene = scene;
        this.name = name;
        this.full = vol;
        this.field_5442 = vol;
        this.field_5441 = pitch;
        this.field_5439 = x;
        this.field_5450 = y;
        this.field_5449 = z;
        this.field_5440 = class_1113.class_1114.field_5476;
    }

    @Override
    public void method_16896() {
        if (!quiet && !scene.over) return;
        left -= quiet ? 0.2f : 0.1f;
        this.field_5442 = full * Math.max(0f, left);
        if (left <= 0f) this.method_24876();
    }
}
