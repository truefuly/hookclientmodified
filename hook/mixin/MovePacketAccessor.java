package hook.mixin;

import net.minecraft.class_2828;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets No Fall change whether a movement says "standing". */
@Mixin(class_2828.class)
public interface MovePacketAccessor {
    @Mutable
    @Accessor(value = "field_29179", remap = false)
    void hook$onGround(boolean value);
}
