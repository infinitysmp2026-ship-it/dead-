package com.pixy.finisher.client;

import com.pixy.finisher.client.ClientSession.Role;
import com.pixy.finisher.core.Phase;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.util.math.MathHelper;

import static com.pixy.finisher.client.AnimationLibrary.*;

/**
 * Applies the finisher choreography to a {@link PlayerEntityModel} after vanilla has posed it.
 * <p>
 * Each part is a blend of the vanilla pose (walking swing, head look) and the scripted pose, controlled by
 * per-group weights that ramp in/out at phase boundaries. That blending is what removes robotic pops: the
 * attacker's real walking animation fades into the grab pose, and fades back out when walking away.
 */
public final class FinisherAnimator {
    private static final int W_HEAD = 0, W_BODY = 1, W_ARMS = 2, W_LEGS = 3;

    // Render thread only, so shared scratch buffers are safe.
    private static final float[] POSE = new float[POSE_SIZE];
    private static final float[] WEIGHTS = new float[4];

    private FinisherAnimator() {
    }

    /** Computes the scripted pose and blend weights for a participant into the given arrays. */
    public static void compute(ClientSession s, Role role, float partial, float[] poseOut, float[] weightsOut) {
        if (role == Role.ATTACKER) {
            attacker(s, partial);
        } else {
            target(s, partial);
        }
        System.arraycopy(POSE, 0, poseOut, 0, POSE_SIZE);
        System.arraycopy(WEIGHTS, 0, weightsOut, 0, 4);
    }

    /** Blends a computed pose over whatever vanilla already did to the (player or armor) model. */
    public static void applyTo(BipedEntityModel<?> m, float[] p, float[] w) {
        m.head.pitch += p[HEAD_PITCH] * w[W_HEAD];
        m.head.yaw += p[HEAD_YAW] * w[W_HEAD];
        m.head.roll += p[HEAD_ROLL] * w[W_HEAD];

        m.body.pitch = MathHelper.lerp(w[W_BODY], m.body.pitch, p[BODY_PITCH]);
        m.body.yaw = MathHelper.lerp(w[W_BODY], m.body.yaw, p[BODY_YAW]);
        m.body.roll = MathHelper.lerp(w[W_BODY], m.body.roll, p[BODY_ROLL]);

        m.rightArm.pitch = MathHelper.lerp(w[W_ARMS], m.rightArm.pitch, p[R_ARM_X]);
        m.rightArm.yaw = MathHelper.lerp(w[W_ARMS], m.rightArm.yaw, p[R_ARM_Y]);
        m.rightArm.roll = MathHelper.lerp(w[W_ARMS], m.rightArm.roll, p[R_ARM_Z]);
        m.leftArm.pitch = MathHelper.lerp(w[W_ARMS], m.leftArm.pitch, p[L_ARM_X]);
        m.leftArm.yaw = MathHelper.lerp(w[W_ARMS], m.leftArm.yaw, p[L_ARM_Y]);
        m.leftArm.roll = MathHelper.lerp(w[W_ARMS], m.leftArm.roll, p[L_ARM_Z]);

        m.rightLeg.pitch = MathHelper.lerp(w[W_LEGS], m.rightLeg.pitch, p[R_LEG_X]);
        m.rightLeg.yaw = MathHelper.lerp(w[W_LEGS], m.rightLeg.yaw, p[R_LEG_Y]);
        m.rightLeg.roll = MathHelper.lerp(w[W_LEGS], m.rightLeg.roll, p[R_LEG_Z]);
        m.leftLeg.pitch = MathHelper.lerp(w[W_LEGS], m.leftLeg.pitch, p[L_LEG_X]);
        m.leftLeg.yaw = MathHelper.lerp(w[W_LEGS], m.leftLeg.yaw, p[L_LEG_Y]);
        m.leftLeg.roll = MathHelper.lerp(w[W_LEGS], m.leftLeg.roll, p[L_LEG_Z]);
        // Since 1.21.2 hat / sleeves / pants are child parts of these, so they follow automatically.
    }

    private static void setWeights(float head, float body, float arms, float legs) {
        WEIGHTS[W_HEAD] = head;
        WEIGHTS[W_BODY] = body;
        WEIGHTS[W_ARMS] = arms;
        WEIGHTS[W_LEGS] = legs;
    }

    // ------------------------------------------------------------------ attacker

    private static void attacker(ClientSession s, float partial) {
        float pt = s.phaseTicks(partial);
        float p = s.progress(partial);
        switch (s.phase) {
            case APPROACH -> {
                System.arraycopy(ATTACKER_READY.v, 0, POSE, 0, POSE_SIZE);
                float ramp = smooth(pt / 8.0f);
                setWeights(0.0f, 0.7f * ramp, 0.6f * ramp, 0.0f);
            }
            case GRAB -> {
                ATTACKER_GRAB.sample(p, POSE);
                float a = smooth(p / 0.25f);
                setWeights(smooth(p / 0.3f), 0.7f + 0.3f * a, 0.6f + 0.4f * a, smooth(p / 0.35f));
            }
            case PUNCH -> {
                ATTACKER_PUNCH.sample(p, POSE);
                setWeights(1.0f, 1.0f, 1.0f, 1.0f);
            }
            case FLIGHT -> {
                ATTACKER_FLIGHT.sample(p, POSE);
                setWeights(1.0f, 1.0f, 1.0f, 1.0f);
            }
            case KNOCKOUT -> {
                ATTACKER_KNOCKOUT.sample(p, POSE);
                setWeights(1.0f, 1.0f, 1.0f, 1.0f);
            }
            case WALK_AWAY -> {
                System.arraycopy(NEUTRAL.v, 0, POSE, 0, POSE_SIZE);
                float w = 1.0f - smooth(p / 0.3f);
                setWeights(w, w, w, w);
            }
        }
    }

    // ------------------------------------------------------------------ target

    private static void target(ClientSession s, float partial) {
        float pt = s.phaseTicks(partial);
        float p = s.progress(partial);
        switch (s.phase) {
            case APPROACH -> {
                System.arraycopy(NEUTRAL.v, 0, POSE, 0, POSE_SIZE);
                setWeights(0.0f, 0.0f, 0.0f, 0.0f);
            }
            case GRAB -> {
                TARGET_GRAB.sample(p, POSE);
                float w = smooth(p / 0.4f);
                setWeights(w, w, w, w);
                struggle(pt, 1.0f);
            }
            case PUNCH -> {
                TARGET_PUNCH.sample(p, POSE);
                setWeights(1.0f, 1.0f, 1.0f, 1.0f);
                if (p < Phase.STRIKE_FRACTION) {
                    struggle(pt, 1.4f);
                }
            }
            case FLIGHT -> {
                TARGET_FLIGHT.sample(p, POSE);
                setWeights(1.0f, 1.0f, 1.0f, 1.0f);
                float flail = MathHelper.sin(pt * 0.9f) * 0.35f;
                POSE[R_LEG_X] += flail;
                POSE[L_LEG_X] -= flail;
                POSE[R_ARM_Z] += MathHelper.sin(pt * 0.7f) * 0.15f;
                POSE[L_ARM_Z] -= MathHelper.sin(pt * 0.7f + 1.0f) * 0.15f;
            }
            case KNOCKOUT -> {
                TARGET_KNOCKOUT.sample(p, POSE);
                setWeights(1.0f, 1.0f, 1.0f, 1.0f);
                float tremble = Math.max(0.0f, 1.0f - p / 0.35f);
                tremble *= tremble;
                POSE[R_ARM_X] += MathHelper.sin(pt * 2.1f) * 0.08f * tremble;
                POSE[L_ARM_X] += MathHelper.sin(pt * 2.4f + 1.0f) * 0.08f * tremble;
                POSE[R_LEG_X] += MathHelper.sin(pt * 2.7f) * 0.06f * tremble;
            }
            case WALK_AWAY -> {
                TARGET_GETUP.sample(p, POSE);
                float w = p < 0.8f ? 1.0f : 1.0f - smooth((p - 0.8f) / 0.2f);
                setWeights(w, w, w, w);
            }
        }
    }

    /** Small panicked wriggle while being held. */
    private static void struggle(float ticks, float amount) {
        float wiggle = MathHelper.sin(ticks * 1.3f) * 0.07f * amount;
        POSE[R_ARM_X] += wiggle;
        POSE[L_ARM_X] -= wiggle;
        POSE[HEAD_YAW] += MathHelper.sin(ticks * 0.9f) * 0.06f * amount;
    }

    // ------------------------------------------------------------------ whole-body tilt (target only)

    /** Degrees the target's whole body is tilted backwards: 0 = standing, 90 = lying flat on its back. */
    public static float tilt(ClientSession s, float partial) {
        float p = s.progress(partial);
        switch (s.phase) {
            case PUNCH:
                if (p <= Phase.STRIKE_FRACTION) {
                    return 0.0f;
                }
                return 20.0f * smooth((p - Phase.STRIKE_FRACTION) / (1.0f - Phase.STRIKE_FRACTION));
            case FLIGHT:
                return MathHelper.lerp(easeOut(p), 20.0f, 78.0f);
            case KNOCKOUT:
                if (p < 0.12f) {
                    return MathHelper.lerp(smooth(p / 0.12f), 78.0f, 90.0f);
                }
                if (p < 0.32f) {
                    // small rebound after the slam
                    return 90.0f - 7.0f * MathHelper.sin((float) Math.PI * (p - 0.12f) / 0.20f);
                }
                return 90.0f;
            case WALK_AWAY:
                if (p < 0.55f) {
                    return 90.0f;
                }
                return 90.0f * (1.0f - smooth((p - 0.55f) / 0.45f));
            default:
                return 0.0f;
        }
    }
}
