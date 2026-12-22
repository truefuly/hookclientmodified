package hook.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import hook.feature.NoFogModule;
import net.minecraft.class_761;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** With "Remove All Fog" the sky stays visible under blindness and darkness. */
@Mixin(class_761.class)
public abstract class NoFogEffectMixin {
    @ModifyReturnValue(method = "method_43788(Lnet/minecraft/class_4184;)Z", at = @At("RETURN"), remap = false, require = 0)
    private boolean hook$skyWithoutFog(boolean hidden) {
        return hidden && !NoFogModule.removesEffects();
    }
}
