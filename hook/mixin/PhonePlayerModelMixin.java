package hook.mixin;

import hook.phone.PhoneFeatureRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10055;
import net.minecraft.class_572;
import net.minecraft.class_591;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players holding their Hook Phone raise the left arm and look down at it. */
@Environment(value = EnvType.CLIENT)
@Mixin(value = {class_591.class})
public abstract class PhonePlayerModelMixin {
    @Inject(method = {"method_62110(Lnet/minecraft/class_10055;)V"}, at = {@At(value = "TAIL")}, remap = false)
    private void hook$phonePose(class_10055 state, CallbackInfo ci) {
        if (!PhoneFeatureRenderer.holding(state.field_53528)) return;
        class_572<?> m = (class_572<?>) (Object) this;
        m.field_27433.field_3654 = -1.05f + (state.field_53410 ? 0.25f : 0f);
        m.field_27433.field_3675 = 0.22f;
        m.field_27433.field_3674 = 0.0f;
        m.field_3398.field_3654 = Math.max(m.field_3398.field_3654, 0.42f);
    }
}
