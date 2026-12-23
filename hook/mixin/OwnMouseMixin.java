package hook.mixin;

import net.minecraft.class_1041;
import net.minecraft.class_3675;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tests in the background (-Dhook.apart): the game thinks it has the mouse, but the real one is never caught, moved or fenced in. */
@Mixin(class_3675.class)
public abstract class OwnMouseMixin {
    private static final boolean HOOK_APART = Boolean.getBoolean("hook.apart");

    @Inject(method = "method_15984", at = @At("HEAD"), cancellable = true)
    private static void hook$leaveIt(class_1041 window, int mode, double x, double y, CallbackInfo ci) {
        if (HOOK_APART) ci.cancel();
    }
}
