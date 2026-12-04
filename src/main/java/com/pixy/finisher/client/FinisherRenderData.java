package com.pixy.finisher.client;

/**
 * Carrier mixed into PlayerEntityRenderState. Since 1.21.2 models no longer see the entity, only a render state, so
 * the pose is computed in the renderer's updateRenderState and read back by the models.
 */
public interface FinisherRenderData {
    void pixy$set(float[] pose, float[] weights, float tilt, float dirX, float dirZ);

    void pixy$clear();

    float[] pixy$pose();

    float[] pixy$weights();

    float pixy$tilt();

    float pixy$dirX();

    float pixy$dirZ();
}
