package hook.mixin;

import hook.phone.PhoneScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_4184;
import net.minecraft.class_757;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom of the Hook Phone camera (only while the camera app is open). */
@Environment(value = EnvType.CLIENT)
@Mixin(value = {class_757.class})
public abstract class PhoneFovMixin {
    @Inject(method = {"method_3196(Lnet/minecraft/class_4184;FZ)F"}, at = {@At(value = "RETURN")}, cancellable = true, remap = false)
    private void hook$phoneZoom(class_4184 camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        float z = PhoneScreen.cameraZoom();
        if (Math.abs(z - 1f) > 0.001f) cir.setReturnValue(Math.min(150f, cir.getReturnValueF() / z));
    }
}
