package hook.mixin;

import hook.feature.HitboxModule;
import net.minecraft.class_1297;
import net.minecraft.class_239;
import net.minecraft.class_746;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** HitBox: lets the crosshair pick a player it only just misses. */
@Mixin(class_746.class)
public abstract class HitboxPickMixin {
    @Inject(method = "method_76762(FLnet/minecraft/class_1297;)Lnet/minecraft/class_239;", at = @At("RETURN"), cancellable = true, remap = false)
    private void hook$pick(float tick, class_1297 camera, CallbackInfoReturnable<class_239> cir) {
        class_239 old = cir.getReturnValue(), now = HitboxModule.pick((class_746) (Object) this, camera, tick, old);
        if (now != old) cir.setReturnValue(now);
    }
}
