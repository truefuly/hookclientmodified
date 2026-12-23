package hook.mixin;

import hook.feature.AntiBreakModule;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_636;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Anti Break: refuses to start or continue breaking a block while the held tool is about to break. */
@Mixin(class_636.class)
public abstract class AntiBreakMixin {
    @Inject(method = "method_2910(Lnet/minecraft/class_2338;Lnet/minecraft/class_2350;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void hook$antiBreakStart(class_2338 pos, class_2350 side, CallbackInfoReturnable<Boolean> cir) {
        if (AntiBreakModule.blocksMining()) cir.setReturnValue(false);
    }

    @Inject(method = "method_2902(Lnet/minecraft/class_2338;Lnet/minecraft/class_2350;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void hook$antiBreakContinue(class_2338 pos, class_2350 side, CallbackInfoReturnable<Boolean> cir) {
        if (AntiBreakModule.blocksMining()) {
            ((class_636)(Object)this).method_2925();
            cir.setReturnValue(false);
        }
    }

    /** Using an item tells the server our view as well: a bot's view has to lie on whole mouse steps there too. */
    @Inject(method = "method_2919(Lnet/minecraft/class_1657;Lnet/minecraft/class_1268;)Lnet/minecraft/class_1269;", at = @At("HEAD"), remap = false)
    private void hook$settleBotView(net.minecraft.class_1657 player, net.minecraft.class_1268 hand, CallbackInfoReturnable<net.minecraft.class_1269> cir) {
        if (player instanceof net.minecraft.class_746 p && hook.feature.ClientBots.anyOn()) hook.utils.MouseTurn.settle(p);
    }

    /** A bot that clicks keeps the view it aimed with for the rest of the tick. */
    @Inject(method = {"method_2919", "method_2896", "method_2905", "method_2917", "method_2910"}, at = @At("HEAD"), remap = false, require = 5)
    private void hook$botClick(CallbackInfoReturnable<?> cir) {
        hook.utils.MouseTurn.clicked();
    }

    @Inject(method = "method_2918", at = @At("HEAD"), remap = false)
    private void hook$botHit(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        hook.utils.MouseTurn.clicked();
    }
}
