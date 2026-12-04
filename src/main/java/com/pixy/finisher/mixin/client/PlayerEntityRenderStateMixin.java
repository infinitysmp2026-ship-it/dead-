package com.pixy.finisher.mixin.client;

import com.pixy.finisher.client.FinisherRenderData;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Adds finisher pose data to the player render state. */
@Mixin(PlayerEntityRenderState.class)
public abstract class PlayerEntityRenderStateMixin implements FinisherRenderData {
    @Unique
    private float[] pixy$pose;
    @Unique
    private float[] pixy$weights;
    @Unique
    private float pixy$tilt;
    @Unique
    private float pixy$dirX;
    @Unique
    private float pixy$dirZ;

    @Override
    public void pixy$set(float[] pose, float[] weights, float tilt, float dirX, float dirZ) {
        this.pixy$pose = pose;
        this.pixy$weights = weights;
        this.pixy$tilt = tilt;
        this.pixy$dirX = dirX;
        this.pixy$dirZ = dirZ;
    }

    @Override
    public void pixy$clear() {
        this.pixy$pose = null;
        this.pixy$weights = null;
        this.pixy$tilt = 0.0f;
    }

    @Override
    public float[] pixy$pose() {
        return pixy$pose;
    }

    @Override
    public float[] pixy$weights() {
        return pixy$weights;
    }

    @Override
    public float pixy$tilt() {
        return pixy$tilt;
    }

    @Override
    public float pixy$dirX() {
        return pixy$dirX;
    }

    @Override
    public float pixy$dirZ() {
        return pixy$dirZ;
    }
}
