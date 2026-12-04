package com.pixy.finisher.mixin.client;

import com.pixy.finisher.client.AnimationLibrary;
import com.pixy.finisher.client.ClientSession;
import com.pixy.finisher.client.FinisherAnimator;
import com.pixy.finisher.client.FinisherClientState;
import com.pixy.finisher.client.FinisherRenderData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Computes the finisher pose for each rendered player (this is where the entity is still available). */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL"))
    private void pixy$collect(AbstractClientPlayerEntity player, PlayerEntityRenderState state, float tickProgress,
                              CallbackInfo ci) {
        FinisherRenderData data = (FinisherRenderData) state;
        ClientSession session = FinisherClientState.byEntity(player.getId());
        if (session == null) {
            data.pixy$clear();
            return;
        }
        ClientSession.Role role = session.roleOf(player.getId());
        float[] pose = new float[AnimationLibrary.POSE_SIZE];
        float[] weights = new float[4];
        FinisherAnimator.compute(session, role, tickProgress, pose, weights);
        float tilt = role == ClientSession.Role.TARGET ? FinisherAnimator.tilt(session, tickProgress) : 0.0f;
        data.pixy$set(pose, weights, tilt, session.dirX, session.dirZ);
    }
}
