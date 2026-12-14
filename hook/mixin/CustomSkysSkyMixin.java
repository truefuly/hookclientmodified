package hook.mixin;

import hook.feature.CustomSkysModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_12076;
import net.minecraft.class_12131;
import net.minecraft.class_2874;
import net.minecraft.class_4184;
import net.minecraft.class_4587;
import net.minecraft.class_638;
import net.minecraft.class_9975;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom Skys: paints the whole sky itself, so the game's sun, moon, stars and sunset stay away. */
@Environment(value = EnvType.CLIENT)
@Mixin(value = {class_9975.class})
public abstract class CustomSkysSkyMixin {
    private boolean hook$painted;

    @Inject(method = {"updateRenderState"}, at = {@At(value = "TAIL")})
    private void hook$readSky(class_638 world, float tick, class_4184 camera, class_12076 state, CallbackInfo ci) {
        CustomSkysModule m = CustomSkysModule.get();
        if (m != null && state.field_64464 == class_2874.class_12326.field_64386) m.extract(world, tick, state);
    }

    @Inject(method = {"renderTopSky"}, at = {@At(value = "HEAD")}, cancellable = true)
    private void hook$paint(int color, CallbackInfo ci) {
        CustomSkysModule m = CustomSkysModule.get();
        this.hook$painted = m != null && m.paint();
        if (this.hook$painted) ci.cancel();
    }

    @Inject(method = {"renderGlowingSky"}, at = {@At(value = "HEAD")}, cancellable = true)
    private void hook$noSunrise(class_4587 matrices, float angle, int color, CallbackInfo ci) {
        if (this.hook$painted) ci.cancel();
    }

    @Inject(method = {"renderCelestialBodies"}, at = {@At(value = "HEAD")}, cancellable = true)
    private void hook$noSunMoonStars(class_4587 matrices, float sun, float moon, float stars, class_12131 phase, float rain, float brightness, CallbackInfo ci) {
        if (this.hook$painted) ci.cancel();
    }

    @Inject(method = {"method_62305()V"}, at = {@At(value = "HEAD")}, cancellable = true, remap = false)
    private void hook$noDarkDisc(CallbackInfo ci) {
        if (this.hook$painted) ci.cancel();
    }

    @Inject(method = {"renderEndSky"}, at = {@At(value = "HEAD")}, cancellable = true)
    private void hook$endSky(CallbackInfo ci) {
        CustomSkysModule m = CustomSkysModule.get();
        if (m != null && m.endSky()) ci.cancel();
    }
}
