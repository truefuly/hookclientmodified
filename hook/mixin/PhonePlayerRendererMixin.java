package hook.mixin;

import hook.phone.PhoneFeatureRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10055;
import net.minecraft.class_1007;
import net.minecraft.class_11890;
import net.minecraft.class_3883;
import net.minecraft.class_5617;
import net.minecraft.class_591;
import net.minecraft.class_922;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(value = EnvType.CLIENT)
@Mixin(value = {class_1007.class})
public abstract class PhonePlayerRendererMixin<T extends class_11890> extends class_922<T, class_10055, class_591> {
    protected PhonePlayerRendererMixin(class_5617.class_5618 ctx, class_591 model, float shadow) {
        super(ctx, model, shadow);
    }

    @Inject(method = {"<init>(Lnet/minecraft/class_5617$class_5618;Z)V"}, at = {@At(value = "TAIL")}, remap = false)
    private void hook$addPhoneLayer(class_5617.class_5618 ctx, boolean slim, CallbackInfo ci) {
        this.method_4046(new PhoneFeatureRenderer((class_3883<class_10055, class_591>) (Object) this));
    }
}
