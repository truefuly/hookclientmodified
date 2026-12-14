package hook.mixin;

import net.minecraft.class_1735;
import net.minecraft.class_465;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where an inventory stands on the screen and which slot the mouse is on. */
@Mixin(class_465.class)
public interface ScreenSpotAccessor {
    @Accessor(value = "field_2776", remap = false)
    int hook$left();

    @Accessor(value = "field_2800", remap = false)
    int hook$top();

    @Accessor(value = "field_2787", remap = false)
    class_1735 hook$hovered();
}
