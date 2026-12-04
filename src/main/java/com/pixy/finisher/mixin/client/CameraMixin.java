package com.pixy.finisher.mixin.client;

import com.pixy.finisher.client.CameraEffects;
import com.pixy.finisher.client.FinisherClientState;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies camera shake and cinematic sway as rotation offsets after vanilla positioned the camera. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private float yaw;
    @Shadow
    private float pitch;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void pixy$shake(CallbackInfo ci) {
        if (!CameraEffects.active()) {
            return;
        }
        float partial = FinisherClientState.partial();
        float newYaw = this.yaw + CameraEffects.yawOffset(partial);
        float newPitch = MathHelper.clamp(this.pitch + CameraEffects.pitchOffset(partial), -90.0f, 90.0f);
        this.setRotation(newYaw, newPitch);
    }
}
