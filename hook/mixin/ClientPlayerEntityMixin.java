/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.authlib.GameProfile
 *  net.minecraft.class_310
 *  net.minecraft.class_638
 *  net.minecraft.class_742
 *  net.minecraft.class_746
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package hook.mixin;

import com.mojang.authlib.GameProfile;
import hook.event.events.SendMovementPacketsEvent;
import hook.event.events.TickEvent;
import hook.manager.EventManager;
import net.minecraft.class_310;
import net.minecraft.class_638;
import net.minecraft.class_742;
import net.minecraft.class_746;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={class_746.class})
public class ClientPlayerEntityMixin
extends class_742 {
    @Shadow
    @Final
    protected class_310 field_3937;

    public ClientPlayerEntityMixin(class_638 world, GameProfile profile) {
        super(world, profile);
    }

    @org.spongepowered.asm.mixin.Unique
    private int hook$botTurned;

    @Inject(method={"sendMovementPackets"}, at={@At(value="HEAD")}, cancellable=true)
    private void onSendMovementPackets(CallbackInfo ci) {
        EventManager.b(new SendMovementPacketsEvent());
        class_746 self = (class_746)(Object)this;
        if (hook.feature.ClientBots.anyOn()) {
            hook$botTurned = 2;
            // a view only the server gets is on its steps already, the camera of the player stays out of it
            if (hook.bots.world.MathClampUtils.isClampActive()) hook.utils.MouseTurn.aside();
            else hook.utils.MouseTurn.bot(self);
        }
        else if (hook$botTurned > 0) { // switched off in the middle of a turn: the last view it set still goes out
            hook$botTurned--;
            hook.utils.MouseTurn.settle(self);
        }
        hook.feature.KillAuraModule.before(self);
        hook.utils.MouseTurn.begins();
        if (hook.feature.FlyModule.dip(self)) {
            hook.feature.KillAuraModule.after(self);
            ci.cancel();
        }
    }

    @Inject(method={"sendMovementPackets"}, at={@At(value="RETURN")})
    private void onMovementSent(CallbackInfo ci) {
        hook.utils.MouseTurn.sent((class_746)(Object)this);
        hook.feature.KillAuraModule.after((class_746)(Object)this);
    }

    @Inject(method={"tick"}, at={@At(value="HEAD")})
    private void onPlayerTick(CallbackInfo ci) {
        EventManager.b(new TickEvent());
        if (hook.feature.ClientBots.onFeet((class_746)(Object)this)) this.field_7489 = 0;
    }
}

