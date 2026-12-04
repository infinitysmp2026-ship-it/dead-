package com.pixy.finisher.mixin.client;

import com.pixy.finisher.client.FinisherAnimator;
import com.pixy.finisher.client.FinisherRenderData;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the finisher pose after vanilla posed the model. Targeting BipedEntityModel (not only the player model)
 * means armor layers get the identical pose and stay aligned with the body.
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V",
            at = @At("TAIL"))
    private void pixy$pose(BipedEntityRenderState state, CallbackInfo ci) {
        if (state instanceof FinisherRenderData data && data.pixy$pose() != null) {
            FinisherAnimator.applyTo((BipedEntityModel<?>) (Object) this, data.pixy$pose(), data.pixy$weights());
        }
    }
}
