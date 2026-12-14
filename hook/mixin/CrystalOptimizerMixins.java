package hook.mixin;

import hook.feature.CrystalOptimizerModule;
import net.minecraft.class_1268;
import net.minecraft.class_1269;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2604;
import net.minecraft.class_2716;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_634;
import net.minecraft.class_636;
import net.minecraft.class_746;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where Crystal Optimizer listens in. */
public final class CrystalOptimizerMixins {
    private CrystalOptimizerMixins() {
    }

    @Mixin(class_636.class)
    public abstract static class Clicks {
        @Unique
        private boolean hook$places;

        @Inject(method = "method_2896(Lnet/minecraft/class_746;Lnet/minecraft/class_1268;Lnet/minecraft/class_3965;)Lnet/minecraft/class_1269;", at = @At("HEAD"), cancellable = true, remap = false)
        private void hook$crystalPlace(class_746 player, class_1268 hand, class_3965 hit, CallbackInfoReturnable<class_1269> cir) {
            this.hook$places = false;
            if (CrystalOptimizerModule.waits(player, hand, hit)) cir.setReturnValue(class_1269.field_5814);
            else this.hook$places = CrystalOptimizerModule.places(player, hand, hit);
        }

        @Inject(method = "method_2896(Lnet/minecraft/class_746;Lnet/minecraft/class_1268;Lnet/minecraft/class_3965;)Lnet/minecraft/class_1269;", at = @At("RETURN"), remap = false)
        private void hook$crystalPlaced(class_746 player, class_1268 hand, class_3965 hit, CallbackInfoReturnable<class_1269> cir) {
            if (this.hook$places && cir.getReturnValue() != null && cir.getReturnValue().method_23665()) CrystalOptimizerModule.placed(hit);
            this.hook$places = false;
        }

        @Inject(method = "method_2918(Lnet/minecraft/class_1657;Lnet/minecraft/class_1297;)V", at = @At("HEAD"), cancellable = true, remap = false)
        private void hook$crystalHit(class_1657 player, class_1297 target, CallbackInfo ci) {
            if (!CrystalOptimizerModule.isGhost(target)) return;
            CrystalOptimizerModule.hitGhost(target);
            ci.cancel();
        }

        @Inject(method = "method_2918(Lnet/minecraft/class_1657;Lnet/minecraft/class_1297;)V", at = @At("RETURN"), remap = false)
        private void hook$crystalWasHit(class_1657 player, class_1297 target, CallbackInfo ci) {
            if (!CrystalOptimizerModule.isGhost(target)) CrystalOptimizerModule.hit(target);
        }

        @Inject(method = {"method_2910(Lnet/minecraft/class_2338;Lnet/minecraft/class_2350;)Z", "method_2902(Lnet/minecraft/class_2338;Lnet/minecraft/class_2350;)Z"}, at = @At("HEAD"), cancellable = true, remap = false)
        private void hook$noDigging(class_2338 at, class_2350 side, CallbackInfoReturnable<Boolean> cir) {
            if (!CrystalOptimizerModule.keepsFromDigging(at)) return;
            ((class_636) (Object) this).method_2925();
            cir.setReturnValue(false);
        }

        // the server does not know the stand-in, so nothing about it is ever sent
        @Inject(method = "method_2905(Lnet/minecraft/class_1657;Lnet/minecraft/class_1297;Lnet/minecraft/class_1268;)Lnet/minecraft/class_1269;", at = @At("HEAD"), cancellable = true, remap = false)
        private void hook$crystalUse(class_1657 player, class_1297 target, class_1268 hand, CallbackInfoReturnable<class_1269> cir) {
            if (CrystalOptimizerModule.isGhost(target)) cir.setReturnValue(class_1269.field_5811);
        }

        @Inject(method = "method_2917(Lnet/minecraft/class_1657;Lnet/minecraft/class_1297;Lnet/minecraft/class_3966;Lnet/minecraft/class_1268;)Lnet/minecraft/class_1269;", at = @At("HEAD"), cancellable = true, remap = false)
        private void hook$crystalUseAt(class_1657 player, class_1297 target, class_3966 at, class_1268 hand, CallbackInfoReturnable<class_1269> cir) {
            if (CrystalOptimizerModule.isGhost(target)) cir.setReturnValue(class_1269.field_5811);
        }
    }

    @Mixin(class_634.class)
    public abstract static class Answers {
        @Inject(method = "method_11112(Lnet/minecraft/class_2604;)V", at = @At("TAIL"), remap = false)
        private void hook$crystalCame(class_2604 packet, CallbackInfo ci) {
            CrystalOptimizerModule.arrived(packet.method_11167());
        }

        @Inject(method = "method_11095(Lnet/minecraft/class_2716;)V", at = @At("TAIL"), remap = false)
        private void hook$crystalWent(class_2716 packet, CallbackInfo ci) {
            CrystalOptimizerModule.removed(packet.method_36548());
        }
    }
}
