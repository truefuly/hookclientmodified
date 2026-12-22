package hook.mixin;

import hook.killfx.KillAnimationModule;
import net.minecraft.class_10042;
import net.minecraft.class_11659;
import net.minecraft.class_12075;
import net.minecraft.class_1309;
import net.minecraft.class_4587;
import net.minecraft.class_922;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mob Kills: the real body goes in its own way instead of just falling over red. */
@Mixin(value = class_922.class, remap = false)
public abstract class MobKillBodyMixin {
    @Inject(method = "method_62355(Lnet/minecraft/class_1309;Lnet/minecraft/class_10042;F)V", at = @At("RETURN"), remap = false)
    private void hook$mobKillState(class_1309 who, class_10042 state, float delta, CallbackInfo ci) {
        KillAnimationModule.bodyState(who, state);
    }

    @Inject(method = "method_4054(Lnet/minecraft/class_10042;Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_12075;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_922;method_4058(Lnet/minecraft/class_10042;Lnet/minecraft/class_4587;FF)V", remap = false), remap = false)
    private void hook$mobKillPose(class_10042 state, class_4587 matrices, class_11659 queue, class_12075 camera, CallbackInfo ci) {
        KillAnimationModule.bodyPose(state, matrices);
    }
}
