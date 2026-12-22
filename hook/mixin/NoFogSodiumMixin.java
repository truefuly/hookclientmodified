package hook.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import hook.feature.NoFogModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sodium draws the chunks with its own copy of the fog, which its add-ons change too. Whoever wrote it last, the
 * chunk shader gets No Fog's distances. Without Sodium (or with a version built differently) nothing happens.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.util.FogParameters", remap = false, priority = 3000)
public abstract class NoFogSodiumMixin {
    @ModifyReturnValue(method = "environmentalStart", at = @At("RETURN"), remap = false, require = 0)
    private float hook$environmentalStart(float value) {
        return NoFogModule.force(0, value);
    }

    @ModifyReturnValue(method = "environmentalEnd", at = @At("RETURN"), remap = false, require = 0)
    private float hook$environmentalEnd(float value) {
        return NoFogModule.force(1, value);
    }

    @ModifyReturnValue(method = "renderStart", at = @At("RETURN"), remap = false, require = 0)
    private float hook$renderStart(float value) {
        return NoFogModule.force(2, value);
    }

    @ModifyReturnValue(method = "renderEnd", at = @At("RETURN"), remap = false, require = 0)
    private float hook$renderEnd(float value) {
        return NoFogModule.force(3, value);
    }

    /** Sodium leaves out chunks behind the fog: without fog there are none. */
    @ModifyReturnValue(method = "cullDistance", at = @At("RETURN"), remap = false, require = 0)
    private float hook$cullDistance(float value) {
        return Math.max(value, Math.min(NoFogModule.force(1, value), NoFogModule.force(3, value)));
    }
}
