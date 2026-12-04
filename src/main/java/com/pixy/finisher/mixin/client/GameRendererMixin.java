package com.pixy.finisher.mixin.client;

import com.pixy.finisher.client.CameraEffects;
import com.pixy.finisher.client.FinisherClientState;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Brief zoom on impact and a slow push-in during the cinematic, applied to the field of view. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void pixy$zoom(CallbackInfoReturnable<Float> cir) {
        if (!CameraEffects.active()) {
            return;
        }
        cir.setReturnValue(cir.getReturnValue() * CameraEffects.fovScale(FinisherClientState.partial()));
    }
}
