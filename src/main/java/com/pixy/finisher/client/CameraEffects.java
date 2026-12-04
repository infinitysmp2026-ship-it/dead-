package com.pixy.finisher.client;

import com.pixy.finisher.config.PixyConfig;
import com.pixy.finisher.core.Compat;
import com.pixy.finisher.network.FinisherImpactS2C;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Camera shake, impact zoom and the slow cinematic sway. Only values are computed here; the actual camera change
 * is applied by {@code CameraMixin} (rotation) and {@code GameRendererMixin} (field of view).
 */
public final class CameraEffects {
    private static final double BYSTANDER_RADIUS = 16.0;

    private static float trauma;
    private static float zoom;
    private static float cinematic;

    private CameraEffects() {
    }

    public static void reset() {
        trauma = 0.0f;
        zoom = 0.0f;
        cinematic = 0.0f;
    }

    public static void tick() {
        trauma = Math.max(0.0f, trauma - 0.035f);
        zoom *= 0.78f;
        if (zoom < 0.01f) {
            zoom = 0.0f;
        }
        boolean on = FinisherClientState.local() != null;
        cinematic = MathHelper.lerp(0.10f, cinematic, on ? 1.0f : 0.0f);
        if (!on && cinematic < 0.01f) {
            cinematic = 0.0f;
        }
    }

    /** 0..1: how much "cinematic mode" is currently faded in (bars, sway, slow push-in). */
    public static float cinematic() {
        return cinematic;
    }

    public static boolean active() {
        return trauma > 0.001f || zoom > 0.001f || cinematic > 0.001f;
    }

    public static void impact(int kind, Vec3d pos, ClientSession session) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        boolean participant = session.involves(mc.player.getId());
        float base = kind == FinisherImpactS2C.KIND_PUNCH ? 1.0f : 0.8f;
        float attenuation;
        if (participant) {
            attenuation = 1.0f;
        } else {
            double dist = Compat.pos(mc.player).distanceTo(pos);
            attenuation = (float) MathHelper.clamp(1.0 - dist / BYSTANDER_RADIUS, 0.0, 1.0) * 0.5f;
        }
        trauma = Math.max(trauma, base * attenuation);
        if (participant) {
            zoom = Math.max(zoom, kind == FinisherImpactS2C.KIND_PUNCH ? 1.0f : 0.6f);
        }
    }

    private static float time(float partial) {
        return FinisherClientState.tick + partial;
    }

    private static float shakeAmplitude(float partial) {
        float t = Math.max(0.0f, trauma - 0.035f * partial);
        return t * t * 4.0f * PixyConfig.get().cameraShakeIntensity;
    }

    public static float yawOffset(float partial) {
        float t = time(partial);
        float amp = shakeAmplitude(partial);
        float shake = amp * (MathHelper.sin(t * 2.3f) + 0.6f * MathHelper.sin(t * 5.1f + 1.7f)) / 1.6f;
        float sway = cinematic * 0.8f * MathHelper.sin(t * 0.045f);
        return shake + sway;
    }

    public static float pitchOffset(float partial) {
        float t = time(partial);
        float amp = shakeAmplitude(partial);
        float shake = amp * 0.8f * (MathHelper.sin(t * 2.9f + 0.4f) + 0.6f * MathHelper.sin(t * 6.3f)) / 1.6f;
        float sway = cinematic * 0.5f * MathHelper.sin(t * 0.06f + 1.0f);
        return shake + sway;
    }

    /** Multiplier for the field of view (below 1 = zoom in). */
    public static float fovScale(float partial) {
        float intensity = MathHelper.clamp(PixyConfig.get().cameraShakeIntensity, 0.0f, 1.5f);
        float impact = zoom * 0.78f * 0.2f * intensity;
        float pushIn = cinematic * 0.04f;
        return 1.0f - Math.min(0.5f, impact + pushIn);
    }
}
