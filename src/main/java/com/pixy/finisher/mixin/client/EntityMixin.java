package com.pixy.finisher.mixin.client;

import com.pixy.finisher.client.FinisherClientState;
import com.pixy.finisher.client.Targeting;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    /** Ignores mouse look for the local attacker while the finisher script steers their facing. */
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void pixy$lockLook(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
        if (FinisherClientState.shouldLockLook((Entity) (Object) this)) {
            ci.cancel();
        }
    }

    /** Purple outline colour for the locked target. */
    @Inject(method = "getTeamColorValue", at = @At("RETURN"), cancellable = true)
    private void pixy$targetColor(CallbackInfoReturnable<Integer> cir) {
        if (Targeting.isTarget((Entity) (Object) this)) {
            cir.setReturnValue(0xB36BFF);
        }
    }
}
