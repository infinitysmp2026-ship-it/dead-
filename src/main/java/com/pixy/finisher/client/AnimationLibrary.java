package com.pixy.finisher.client;

import net.minecraft.util.math.MathHelper;

/**
 * Keyframe data for the finisher choreography. Poses are absolute model-part rotations in radians
 * (negative pitch = forward/up for limbs, positive body pitch = lean forward).
 * Tracks interpolate between poses with smoothstep easing so no motion starts or stops abruptly.
 */
public final class AnimationLibrary {
    // Indices into a pose array.
    public static final int HEAD_PITCH = 0, HEAD_YAW = 1, HEAD_ROLL = 2;
    public static final int BODY_PITCH = 3, BODY_YAW = 4, BODY_ROLL = 5;
    public static final int R_ARM_X = 6, R_ARM_Y = 7, R_ARM_Z = 8;
    public static final int L_ARM_X = 9, L_ARM_Y = 10, L_ARM_Z = 11;
    public static final int R_LEG_X = 12, R_LEG_Y = 13, R_LEG_Z = 14;
    public static final int L_LEG_X = 15, L_LEG_Y = 16, L_LEG_Z = 17;
    public static final int POSE_SIZE = 18;

    private AnimationLibrary() {
    }

    // ------------------------------------------------------------------ pose + track types

    /** Immutable-by-convention pose, built with a fluent API. */
    public static final class Pose {
        final float[] v = new float[POSE_SIZE];

        Pose head(float pitch, float yaw, float roll) {
            v[HEAD_PITCH] = pitch;
            v[HEAD_YAW] = yaw;
            v[HEAD_ROLL] = roll;
            return this;
        }

        Pose body(float pitch, float yaw, float roll) {
            v[BODY_PITCH] = pitch;
            v[BODY_YAW] = yaw;
            v[BODY_ROLL] = roll;
            return this;
        }

        Pose rArm(float x, float y, float z) {
            v[R_ARM_X] = x;
            v[R_ARM_Y] = y;
            v[R_ARM_Z] = z;
            return this;
        }

        Pose lArm(float x, float y, float z) {
            v[L_ARM_X] = x;
            v[L_ARM_Y] = y;
            v[L_ARM_Z] = z;
            return this;
        }

        Pose rLeg(float x, float y, float z) {
            v[R_LEG_X] = x;
            v[R_LEG_Y] = y;
            v[R_LEG_Z] = z;
            return this;
        }

        Pose lLeg(float x, float y, float z) {
            v[L_LEG_X] = x;
            v[L_LEG_Y] = y;
            v[L_LEG_Z] = z;
            return this;
        }
    }

    /** Time-ordered keyframes. {@code times} must start at 0, end at 1 and be strictly increasing. */
    public static final class Track {
        private final float[] times;
        private final Pose[] poses;

        Track(float[] times, Pose... poses) {
            if (times.length != poses.length || times.length < 2) {
                throw new IllegalArgumentException("times/poses mismatch");
            }
            this.times = times;
            this.poses = poses;
        }

        public void sample(float t, float[] out) {
            if (t <= times[0]) {
                System.arraycopy(poses[0].v, 0, out, 0, POSE_SIZE);
                return;
            }
            int last = times.length - 1;
            if (t >= times[last]) {
                System.arraycopy(poses[last].v, 0, out, 0, POSE_SIZE);
                return;
            }
            int i = 0;
            while (i < last - 1 && t > times[i + 1]) {
                i++;
            }
            float local = (t - times[i]) / (times[i + 1] - times[i]);
            float e = smooth(local);
            float[] a = poses[i].v;
            float[] b = poses[i + 1].v;
            for (int k = 0; k < POSE_SIZE; k++) {
                out[k] = a[k] + (b[k] - a[k]) * e;
            }
        }
    }

    // ------------------------------------------------------------------ easing

    public static float smooth(float x) {
        x = MathHelper.clamp(x, 0.0f, 1.0f);
        return x * x * (3.0f - 2.0f * x);
    }

    public static float easeOut(float x) {
        x = MathHelper.clamp(x, 0.0f, 1.0f);
        return 1.0f - (1.0f - x) * (1.0f - x);
    }

    // ------------------------------------------------------------------ attacker poses (right-handed punch)

    static final Pose NEUTRAL = new Pose();

    static final Pose A_READY = new Pose()
            .head(0.0f, 0.0f, 0.0f).body(0.10f, 0.0f, 0.0f)
            .rArm(-0.85f, -0.22f, 0.06f).lArm(-0.85f, 0.22f, -0.06f)
            .rLeg(0.0f, 0.0f, 0.0f).lLeg(0.0f, 0.0f, 0.0f);

    static final Pose A_REACH = new Pose()
            .head(0.15f, 0.0f, 0.0f).body(0.25f, 0.0f, 0.0f)
            .rArm(-1.50f, -0.30f, 0.02f).lArm(-1.50f, 0.30f, -0.02f)
            .rLeg(-0.20f, 0.0f, 0.03f).lLeg(0.28f, 0.0f, -0.03f);

    static final Pose A_CLUTCH = new Pose()
            .head(0.12f, 0.0f, 0.0f).body(0.30f, 0.0f, 0.0f)
            .rArm(-1.25f, -0.55f, 0.0f).lArm(-1.30f, 0.55f, 0.0f)
            .rLeg(-0.26f, 0.0f, 0.04f).lLeg(0.32f, 0.0f, -0.04f);

    static final Pose A_WINDUP = new Pose()
            .head(0.0f, -0.15f, 0.0f).body(0.18f, 0.55f, 0.0f)
            .rArm(0.85f, 0.45f, 0.55f).lArm(-1.0f, 0.55f, -0.10f)
            .rLeg(0.45f, 0.0f, 0.06f).lLeg(-0.45f, 0.0f, -0.06f);

    static final Pose A_STRIKE = new Pose()
            .head(-0.05f, 0.20f, 0.0f).body(0.35f, -0.50f, 0.0f)
            .rArm(-1.62f, -0.10f, 0.0f).lArm(0.50f, -0.20f, -0.50f)
            .rLeg(0.70f, 0.0f, 0.04f).lLeg(-0.75f, 0.0f, -0.04f);

    static final Pose A_FOLLOW = new Pose()
            .head(0.05f, 0.10f, 0.0f).body(0.25f, -0.35f, 0.0f)
            .rArm(-1.45f, -0.15f, 0.05f).lArm(0.35f, -0.20f, -0.40f)
            .rLeg(0.65f, 0.0f, 0.04f).lLeg(-0.70f, 0.0f, -0.04f);

    static final Pose A_HOLD = new Pose()
            .head(0.08f, 0.05f, 0.0f).body(0.18f, -0.20f, 0.0f)
            .rArm(-1.00f, -0.20f, 0.10f).lArm(0.20f, 0.0f, -0.25f)
            .rLeg(0.50f, 0.0f, 0.04f).lLeg(-0.50f, 0.0f, -0.04f);

    public static final Track ATTACKER_GRAB = new Track(new float[]{0.0f, 0.5f, 1.0f},
            A_READY, A_REACH, A_CLUTCH);
    public static final Track ATTACKER_PUNCH = new Track(new float[]{0.0f, 0.40f, 0.62f, 1.0f},
            A_CLUTCH, A_WINDUP, A_STRIKE, A_FOLLOW);
    public static final Track ATTACKER_FLIGHT = new Track(new float[]{0.0f, 1.0f}, A_FOLLOW, A_HOLD);
    public static final Track ATTACKER_KNOCKOUT = new Track(new float[]{0.0f, 0.55f, 1.0f},
            A_HOLD, A_HOLD, NEUTRAL);
    public static final Pose ATTACKER_READY = A_READY;

    // ------------------------------------------------------------------ target poses

    static final Pose V_GRABBED = new Pose()
            .head(-0.22f, 0.0f, 0.0f).body(-0.15f, 0.0f, 0.0f)
            .rArm(-0.15f, 0.0f, 0.55f).lArm(-0.15f, 0.0f, -0.55f)
            .rLeg(0.12f, 0.0f, 0.05f).lLeg(-0.05f, 0.0f, -0.05f);

    static final Pose V_BRACE = new Pose()
            .head(0.25f, 0.0f, 0.0f).body(-0.20f, 0.0f, 0.0f)
            .rArm(-0.30f, 0.0f, 0.70f).lArm(-0.30f, 0.0f, -0.70f)
            .rLeg(0.15f, 0.0f, 0.05f).lLeg(-0.05f, 0.0f, -0.05f);

    static final Pose V_HIT = new Pose()
            .head(-0.75f, 0.35f, 0.15f).body(-0.55f, 0.0f, 0.10f)
            .rArm(0.90f, 0.0f, 1.10f).lArm(0.60f, 0.0f, -1.30f)
            .rLeg(0.50f, 0.0f, 0.10f).lLeg(-0.25f, 0.0f, -0.10f);

    static final Pose V_FLY1 = new Pose()
            .head(-0.45f, 0.20f, 0.10f).body(-0.20f, 0.0f, 0.0f)
            .rArm(0.10f, 0.0f, 1.55f).lArm(0.10f, 0.0f, -1.55f)
            .rLeg(0.55f, 0.0f, 0.15f).lLeg(-0.20f, 0.0f, -0.15f);

    static final Pose V_FLY2 = new Pose()
            .head(-0.25f, 0.10f, 0.05f).body(-0.10f, 0.0f, 0.0f)
            .rArm(0.30f, 0.0f, 1.10f).lArm(0.30f, 0.0f, -1.10f)
            .rLeg(0.25f, 0.0f, 0.10f).lLeg(0.15f, 0.0f, -0.10f);

    static final Pose V_SLAM = new Pose()
            .head(-0.55f, 0.15f, 0.0f).body(-0.20f, 0.0f, 0.0f)
            .rArm(0.60f, 0.0f, 1.30f).lArm(0.50f, 0.0f, -1.35f)
            .rLeg(0.20f, 0.0f, 0.12f).lLeg(0.20f, 0.0f, -0.12f);

    static final Pose V_LIMP = new Pose()
            .head(-0.05f, 0.40f, 0.12f).body(0.0f, 0.08f, 0.0f)
            .rArm(0.15f, 0.0f, 0.30f).lArm(-0.10f, 0.0f, -0.50f)
            .rLeg(0.0f, -0.10f, 0.10f).lLeg(0.05f, 0.12f, -0.16f);

    static final Pose V_GETUP = new Pose()
            .head(0.35f, 0.0f, 0.0f).body(0.40f, 0.0f, 0.0f)
            .rArm(-0.50f, 0.0f, 0.40f).lArm(-0.50f, 0.0f, -0.40f)
            .rLeg(-0.30f, 0.0f, 0.05f).lLeg(0.10f, 0.0f, -0.05f);

    public static final Track TARGET_GRAB = new Track(new float[]{0.0f, 0.45f, 1.0f},
            NEUTRAL, V_GRABBED, V_GRABBED);
    public static final Track TARGET_PUNCH = new Track(new float[]{0.0f, 0.5f, 0.62f, 0.75f, 1.0f},
            V_GRABBED, V_BRACE, V_BRACE, V_HIT, V_HIT);
    public static final Track TARGET_FLIGHT = new Track(new float[]{0.0f, 0.5f, 1.0f}, V_HIT, V_FLY1, V_FLY2);
    public static final Track TARGET_KNOCKOUT = new Track(new float[]{0.0f, 0.12f, 0.35f, 1.0f},
            V_FLY2, V_SLAM, V_LIMP, V_LIMP);
    public static final Track TARGET_GETUP = new Track(new float[]{0.0f, 0.5f, 0.7f, 1.0f},
            V_LIMP, V_LIMP, V_GETUP, NEUTRAL);
}
