package hook.mixin;

import net.minecraft.class_312;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the game thinks the mouse is, in window units. */
@Mixin(class_312.class)
public interface MouseSpotAccessor {
    @Accessor(value = "field_1795", remap = false)
    void hook$setX(double x);

    @Accessor(value = "field_1794", remap = false)
    void hook$setY(double y);
}
