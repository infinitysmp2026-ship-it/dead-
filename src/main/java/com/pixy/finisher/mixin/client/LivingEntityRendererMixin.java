package com.pixy.finisher.mixin.client;

import com.pixy.finisher.client.FinisherRenderData;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tilts the target's whole body (flight / knockout). Injected at the head of setupTransforms so the rotation happens
 * in world-aligned space about the feet; the renderer's own push/pop around the entity cleans it up.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V",
            at = @At("HEAD"))
    private void pixy$tilt(LivingEntityRenderState state, MatrixStack matrices, float bodyYaw, float baseHeight,
                           CallbackInfo ci) {
        if (!(state instanceof FinisherRenderData data)) {
            return;
        }
        float tilt = data.pixy$tilt();
        if (tilt < 0.5f) {
            return;
        }
        float k = MathHelper.sin(tilt * MathHelper.RADIANS_PER_DEGREE);
        matrices.translate(0.0, 0.13 * k, 0.0);
        matrices.multiply(RotationAxis.of(new Vector3f(data.pixy$dirZ(), 0.0f, -data.pixy$dirX()))
                .rotationDegrees(tilt));
    }
}
