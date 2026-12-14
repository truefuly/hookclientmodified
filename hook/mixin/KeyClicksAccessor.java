package hook.mixin;

import net.minecraft.class_304;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How often a key was pressed since the game last looked. */
@Mixin(class_304.class)
public interface KeyClicksAccessor {
    @Accessor(value = "field_1661", remap = false)
    int hook$getClicks();
}
