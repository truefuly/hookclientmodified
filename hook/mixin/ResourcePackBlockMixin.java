package hook.mixin;

import hook.feature.ResourceBlockerModule;
import java.util.UUID;
import net.minecraft.class_2720;
import net.minecraft.class_2856;
import net.minecraft.class_310;
import net.minecraft.class_8673;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Resource Blocker: answers like a client that loaded the pack, without downloading it.
 *
 * <p>The packet first arrives on the network thread. Answering there broke joining servers that send the pack right
 * after login ("Sending unknown packet serverbound/minecraft:resource_pack"): the client only switches its outgoing
 * side from login to configuration once the main thread has handled the login, so the answer went out in the login
 * state. Like vanilla, the answer is now sent from the main thread, after everything received before it.
 */
@Mixin(class_8673.class)
public abstract class ResourcePackBlockMixin {
    @Inject(method = "method_52784(Lnet/minecraft/class_2720;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void hook$blockPack(class_2720 packet, CallbackInfo ci) {
        if (!ResourceBlockerModule.active()) return;
        class_8673 handler = (class_8673) (Object) this;
        UUID id = packet.comp_2158();
        ci.cancel();
        class_310 mc = class_310.method_1551();
        Runnable answer = () -> {
            try {
                handler.method_52787(new class_2856(id, class_2856.class_2857.field_13016));
                handler.method_52787(new class_2856(id, class_2856.class_2857.field_47704));
                handler.method_52787(new class_2856(id, class_2856.class_2857.field_13017));
                ResourceBlockerModule.blocked();
            } catch (Throwable t) {
                System.err.println("[Resource Blocker] could not answer the resource pack: " + t);
            }
        };
        if (mc.method_18854()) answer.run();
        else mc.execute(answer);
    }
}
