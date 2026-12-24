package hook.mixin;

import hook.feature.AutoSellModule;
import net.minecraft.class_2649;
import net.minecraft.class_2653;
import net.minecraft.class_2678;
import net.minecraft.class_634;
import net.minecraft.class_9919;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** DaniSMP Autosell: container packets, logins and the frame limit while minimized. None of them can stop the game from starting. */
public final class AutoSellMixins {
    private AutoSellMixins() {
    }

    @Mixin(value = class_634.class, remap = false)
    public abstract static class Packets {
        @Inject(method = "method_11153(Lnet/minecraft/class_2649;)V", at = @At("TAIL"), require = 0, remap = false)
        private void hook$sellContent(class_2649 packet, CallbackInfo ci) {
            AutoSellModule.content();
        }

        @Inject(method = "method_11109(Lnet/minecraft/class_2653;)V", at = @At("TAIL"), require = 0, remap = false)
        private void hook$sellSlot(class_2653 packet, CallbackInfo ci) {
            AutoSellModule.content();
        }

        @Inject(method = "method_11120(Lnet/minecraft/class_2678;)V", at = @At("TAIL"), require = 0, remap = false)
        private void hook$sellJoined(class_2678 packet, CallbackInfo ci) {
            AutoSellModule.joined();
        }
    }

    @Mixin(value = class_9919.class, remap = false)
    public abstract static class Frames {
        @Shadow(remap = false)
        public abstract class_9919.class_10601 method_66514();

        @Inject(method = "method_61937()I", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
        private void hook$sellFrames(CallbackInfoReturnable<Integer> cir) {
            int limit = cir.getReturnValueI();
            if (limit >= 60) return;
            int now = AutoSellModule.frames(limit, this.method_66514() != class_9919.class_10601.field_55843);
            if (now != limit) cir.setReturnValue(now);
        }
    }
}
