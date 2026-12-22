package hook.mixin;

import hook.feature.AntiScreenshareModule;
import net.minecraft.class_312;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stream Proof: the mouse is never caught or let go while the open menu is put aside for the viewers' picture. */
@Mixin(class_312.class)
public abstract class AntiScreenshareMouseMixin {
    @Inject(method = {"method_1612", "method_1610"}, at = @At("HEAD"), cancellable = true)
    private void hook$notNow(CallbackInfo ci) {
        if (AntiScreenshareModule.SCREEN_AWAY) ci.cancel();
    }
}
