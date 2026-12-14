package hook.mixin;

import hook.feature.CustomSkysModule;
import net.minecraft.class_765;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Custom Skys: the world below gets the brightness and a touch of the colour of the painted sky. */
@Mixin(value = {class_765.class})
public abstract class CustomSkysLightMixin {
    @ModifyArg(method = {"method_3313(F)V"}, remap = false, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 1, remap = false))
    private float hook$skyStrength(float strength) {
        return CustomSkysModule.skyLight(strength);
    }

    @ModifyArg(method = {"method_3313(F)V"}, remap = false, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 0, remap = false))
    private Vector3fc hook$skyColor(Vector3fc color) {
        return CustomSkysModule.skyLight(color);
    }
}
