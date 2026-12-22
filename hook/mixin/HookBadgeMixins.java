package hook.mixin;

import hook.manager.HookUsers;
import net.minecraft.class_2561;
import net.minecraft.class_355;
import net.minecraft.class_640;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The HK icon in front of the names of players who run HookVisuals (name tag and tab list). */
public final class HookBadgeMixins {
    private HookBadgeMixins() {
    }

    @Mixin(net.minecraft.class_897.class)
    public abstract static class NameTag {
        @Inject(method = "method_62354(Lnet/minecraft/class_1297;Lnet/minecraft/class_10017;F)V", at = @At("TAIL"), remap = false)
        private void hook$badge(net.minecraft.class_1297 entity, net.minecraft.class_10017 state, float tickDelta, CallbackInfo ci) {
            if (!(entity instanceof net.minecraft.class_1657)) return;
            net.minecraft.class_310 mc = net.minecraft.class_310.method_1551();
            // own name tag in third person, so you see your own HK badge too
            if (state.field_53337 == null && entity == mc.field_1724 && HookUsers.enabled() && !mc.field_1690.field_1842 && mc.field_1690.method_31044() != net.minecraft.class_5498.field_26664 && !entity.method_5767() && hook.phone.PhoneScreen.selfieDistance() <= 0.0f) { // not in front of your face in a phone selfie
                state.field_53337 = entity.method_5476();
                state.field_53338 = entity.method_56072().method_55679(net.minecraft.class_9064.field_47745, 0, entity.method_5705(tickDelta));
            }
            if (state.field_53337 != null) state.field_53337 = HookUsers.tag(entity.method_5667(), state.field_53337);
        }
    }

    @Mixin(class_355.class)
    public abstract static class TabList {
        @Inject(method = "method_1918(Lnet/minecraft/class_640;)Lnet/minecraft/class_2561;", at = @At("RETURN"), cancellable = true, remap = false)
        private void hook$badge(class_640 entry, CallbackInfoReturnable<class_2561> cir) {
            class_2561 name = cir.getReturnValue();
            class_2561 tagged = HookUsers.tag(entry.method_2966().id(), name);
            if (tagged != name) cir.setReturnValue(tagged);
        }
    }
}
