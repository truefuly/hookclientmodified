package hook.mixin;

import hook.phone.PhoneScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_4184;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Hook Phone selfie camera: the view sits at arm's length (where the phone is), not 4 blocks away. */
@Environment(value = EnvType.CLIENT)
@Mixin(value = {class_4184.class})
public abstract class PhoneSelfieMixin {
    @ModifyVariable(method = {"method_19318(F)F"}, at = @At(value = "HEAD"), argsOnly = true, remap = false)
    private float hook$selfieDistance(float distance) {
        float d = PhoneScreen.selfieDistance();
        return d > 0f ? Math.min(distance, d) : distance;
    }
}
