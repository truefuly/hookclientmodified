package hook.mixin;

import hook.utils.GuiFade;
import net.minecraft.class_11228;
import net.minecraft.class_11239;
import net.minecraft.class_11245;
import net.minecraft.class_11246;
import net.minecraft.class_11252;
import net.minecraft.class_11256;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Items and figures in the menu fade together with their page instead of staying solid until it is gone. */
public final class GuiFadeMixins {
    private GuiFadeMixins() {
    }

    @Mixin(value = {class_11245.class, class_11252.class}, remap = false)
    public abstract static class State implements GuiFade {
        @Unique
        private final float hook$fade = GuiFade.NOW[0];

        @Override
        public float hook$fade() {
            return this.hook$fade;
        }
    }

    @Mixin(value = class_11228.class, remap = false)
    public abstract static class Items {
        @ModifyConstant(method = "method_70887", constant = @Constant(intValue = -1), require = 0, remap = false)
        private int hook$fadeItem(int color, class_11245 state, float u, float v, int size, int atlas) {
            return GuiFade.tint(color, state);
        }
    }

    @Mixin(value = class_11239.class, remap = false)
    public abstract static class Figures {
        @ModifyConstant(method = "method_72114", constant = @Constant(intValue = -1), require = 0, remap = false)
        private int hook$fadeFigure(int color, class_11256 state, class_11246 gui) {
            return GuiFade.tint(color, state);
        }
    }
}
