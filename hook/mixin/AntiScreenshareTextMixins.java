package hook.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import hook.feature.AntiScreenshareModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_2561;
import net.minecraft.class_303;
import net.minecraft.class_329;
import net.minecraft.class_332;
import net.minecraft.class_338;
import net.minecraft.class_7469;
import net.minecraft.class_7591;
import net.minecraft.class_9779;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Anti Screenshare: chat lines and action bar texts written by the client itself are left out of the clean frame. */
public final class AntiScreenshareTextMixins {
    private AntiScreenshareTextMixins() {
    }

    @Mixin(class_338.class)
    public abstract static class Chat {
        @Shadow(remap = false) @Final @Mutable private List<class_303.class_7590> field_2064;
        @Unique private boolean hook$own;
        @Unique private class_303.class_7590 hook$before;

        @WrapMethod(method = "method_44811(Lnet/minecraft/class_2561;Lnet/minecraft/class_7469;Lnet/minecraft/class_7591;)V", remap = false)
        private void hook$add(class_2561 text, class_7469 signature, class_7591 tag, Operation<Void> original) {
            boolean old = this.hook$own;
            this.hook$own = AntiScreenshareModule.fromClient();
            try {
                original.call(text, signature, tag);
            } finally {
                this.hook$own = old;
            }
        }

        @Inject(method = "method_1815(Lnet/minecraft/class_303;)V", at = @At("HEAD"), remap = false)
        private void hook$lineHead(class_303 message, CallbackInfo ci) {
            this.hook$before = this.field_2064.isEmpty() ? null : this.field_2064.get(0);
        }

        @Inject(method = "method_1815(Lnet/minecraft/class_303;)V", at = @At("TAIL"), remap = false)
        private void hook$lineTail(class_303 message, CallbackInfo ci) {
            class_303.class_7590 before = this.hook$before;
            this.hook$before = null;
            if (this.hook$own) AntiScreenshareModule.markMessage(message.comp_893());
            else if (!AntiScreenshareModule.ownMessage(message.comp_893())) return; // also after the chat was re-wrapped
            for (class_303.class_7590 line : this.field_2064) {
                if (line == before) break;
                AntiScreenshareModule.markLine(line);
            }
        }

        @WrapMethod(method = "method_1805(Lnet/minecraft/class_338$class_12233;IIZ)V", remap = false)
        private void hook$render(class_338.class_12233 access, int height, int ticks, boolean focused, Operation<Void> original) {
            if (!AntiScreenshareModule.CLEAN_PASS && !AntiScreenshareModule.FULL_PASS) {
                original.call(access, height, ticks, focused);
                return;
            }
            List<class_303.class_7590> all = this.field_2064;
            List<class_303.class_7590> clean = new ArrayList<>(all.size());
            for (class_303.class_7590 line : all) if (!AntiScreenshareModule.ownLine(line)) clean.add(line);
            if (clean.size() == all.size() || AntiScreenshareModule.FULL_PASS) {
                if (clean.size() != all.size()) AntiScreenshareModule.CLIENT_DREW = true;
                original.call(access, height, ticks, focused);
                return;
            }
            this.field_2064 = clean;
            try {
                original.call(access, height, ticks, focused);
            } finally {
                this.field_2064 = all;
            }
        }
    }

    @Mixin(class_329.class)
    public abstract static class ActionBar {
        @Shadow(remap = false) private int field_2041;
        @Unique private boolean hook$ownText;

        @Inject(method = "method_1758(Lnet/minecraft/class_2561;Z)V", at = @At("HEAD"), remap = false)
        private void hook$set(class_2561 text, boolean rainbow, CallbackInfo ci) {
            this.hook$ownText = AntiScreenshareModule.fromClient();
        }

        @WrapMethod(method = "method_55800(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", remap = false)
        private void hook$draw(class_332 ctx, class_9779 tick, Operation<Void> original) {
            if (this.hook$ownText && this.field_2041 > 0) {
                if (AntiScreenshareModule.CLEAN_PASS) return;
                if (AntiScreenshareModule.FULL_PASS) AntiScreenshareModule.CLIENT_DREW = true;
            }
            original.call(ctx, tick);
        }
    }
}
