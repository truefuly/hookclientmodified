package hook.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import hook.feature.NoFogModule;
import java.nio.ByteBuffer;
import net.minecraft.class_4184;
import net.minecraft.class_638;
import net.minecraft.class_7285;
import net.minecraft.class_758;
import net.minecraft.class_9779;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * No Fog. The distances are written into vanilla's FogData itself, right after it is filled and before anything reads
 * it: Sodium's terrain fog copies FogData's fields (not the buffer arguments), so changing only the upload left the
 * chunks fogged. The colour is still tinted on the upload. Mods such as Sodium Extra change the distances once more
 * after that, so the upload itself takes our values last ({@link NoFogModule#force}).
 */
@Mixin(value = {class_758.class}, priority = 3000)
public abstract class NoFogMixin {
    @Inject(method = {"method_3211(Lnet/minecraft/class_4184;ILnet/minecraft/class_9779;FLnet/minecraft/class_638;)Lorg/joml/Vector4f;"},
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;", remap = false), remap = false)
    private void hook$noFogData(class_4184 camera, int viewDistance, class_9779 tick, float skyDarkness, class_638 world, CallbackInfoReturnable<Vector4f> cir, @Local class_7285 data) {
        float[] fog = {data.field_60582, data.field_60584, data.field_60583, data.field_60585, data.field_60099, data.field_60100};
        // other mods may have packed their own meaning into the render distance fog: start from the real one
        fog[3] = Math.max(16.0f, viewDistance * 16.0f);
        NoFogModule.decide(camera, fog);
        data.field_60582 = fog[0];
        data.field_60584 = fog[1];
        data.field_60583 = fog[2];
        data.field_60585 = fog[3];
        data.field_60099 = fog[4];
        data.field_60100 = fog[5];
    }

    @ModifyArgs(method = {"method_3211(Lnet/minecraft/class_4184;ILnet/minecraft/class_9779;FLnet/minecraft/class_638;)Lorg/joml/Vector4f;"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/class_758;method_71110(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", remap = false), remap = false)
    private void hook$noFog(Args args, class_4184 camera, int viewDistance, class_9779 tick, float skyDarkness, class_638 world) {
        // distances already come from the rewritten FogData; only tint the colour here
        Vector4f color = new Vector4f((Vector4fc) args.get(2));
        NoFogModule.tint(camera, color);
        args.set(2, color);
    }

    @WrapMethod(method = "method_71110(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", remap = false)
    private void hook$lastWord(ByteBuffer buffer, int at, Vector4f color, float envStart, float envEnd, float edgeStart, float edgeEnd, float sky, float clouds, Operation<Void> original) {
        original.call(buffer, at, color, NoFogModule.force(0, envStart), NoFogModule.force(1, envEnd), NoFogModule.force(2, edgeStart),
                NoFogModule.force(3, edgeEnd), NoFogModule.force(4, sky), NoFogModule.force(5, clouds));
    }
}
